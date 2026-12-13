package lk.ousl.flashsale.order.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.net.SocketTimeoutException;
import java.util.List;
import java.util.Optional;
import lk.ousl.flashsale.order.dto.*;
import lk.ousl.flashsale.order.exception.ResourceNotFoundException;
import lk.ousl.flashsale.order.model.Order;
import lk.ousl.flashsale.order.repository.OrderRepository;
import lk.ousl.flashsale.order.service.OrderService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.ResourceAccessException;

@Service
public class OrderServiceImpl implements OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderServiceImpl.class);

    private final OrderRepository repository;
    private final RemoteServiceClient remoteClient;
    private final ObjectMapper objectMapper;

    public OrderServiceImpl(
            OrderRepository repository,
            RemoteServiceClient remoteClient,
            ObjectMapper objectMapper
    ) {
        this.repository = repository;
        this.remoteClient = remoteClient;
        this.objectMapper = objectMapper;
    }

    @Override
    public OrderResponse placeOrder(OrderRequest request) {
        String idempotencyKey = normalizeKey(request.idempotencyKey());
        if (idempotencyKey != null) {
            Optional<Order> existingOpt = repository.findByIdempotencyKey(idempotencyKey);
            if (existingOpt.isPresent()) {
                Order existing = existingOpt.get();
                if (existing.getStatus() == Order.Status.CONFIRMED
                        || existing.getStatus() == Order.Status.REJECTED) {
                    return toResponse(existing);
                }
                // Resume PENDING order from payment using the same order ID
                return attemptPayment(existing, request.paymentMethod(), true);
            }
        }

        Order order = new Order();
        order.setCustomerId(request.customerId());
        order.setProductId(request.productId());
        order.setQuantity(request.quantity());
        order.setTotalAmount(BigDecimal.ZERO);
        order.setStatus(Order.Status.PENDING);
        order.setIdempotencyKey(idempotencyKey);
        order = repository.save(order);

        boolean stockReserved = false;
        try {
            // 1. Validate customer exists
            remoteClient.getCustomer(request.customerId());

            // 2. Fetch product price
            ProductDto product = remoteClient.getProduct(request.productId());
            BigDecimal totalAmount = product.price().multiply(BigDecimal.valueOf(request.quantity()));
            order.setTotalAmount(totalAmount);

            // 3. Reserve stock in inventory-service using stable order ID
            remoteClient.reserveInventory(order.getId(), request.productId(), request.quantity());
            stockReserved = true;
        } catch (Exception ex) {
            if (stockReserved) {
                safeReleaseInventory(order);
            }
            order.setStatus(Order.Status.REJECTED);
            order.setReason(extractErrorMessage(ex));
            return toResponse(repository.save(order));
        }

        return attemptPayment(order, request.paymentMethod(), idempotencyKey != null);
    }

    private OrderResponse attemptPayment(Order order, String paymentMethod, boolean hasIdempotencyKey) {
        String method = (paymentMethod == null || paymentMethod.isBlank()) ? "CARD" : paymentMethod;
        try {
            PaymentDto payment = remoteClient.createPayment(
                    new PaymentRequest(order.getId(), order.getTotalAmount(), method));
            if (payment == null || "FAILED".equalsIgnoreCase(payment.status())) {
                safeReleaseInventory(order);
                order.setStatus(Order.Status.REJECTED);
                order.setReason("Payment failed");
                return toResponse(repository.save(order));
            }
            order.setStatus(Order.Status.CONFIRMED);
            order.setReason("Order confirmed");
            return toResponse(repository.save(order));
        } catch (Exception ex) {
            if (hasIdempotencyKey && isUnknownPaymentOutcome(ex)) {
                order.setStatus(Order.Status.PENDING);
                order.setReason("Payment outcome unknown; retry with same idempotencyKey");
                return toResponse(repository.save(order));
            }
            safeReleaseInventory(order);
            order.setStatus(Order.Status.REJECTED);
            order.setReason("Payment failed: " + extractErrorMessage(ex));
            return toResponse(repository.save(order));
        }
    }

    private void safeReleaseInventory(Order order) {
        try {
            remoteClient.releaseInventory(order.getId(), order.getProductId());
        } catch (Exception releaseEx) {
            log.error("Failed to release inventory for orderId={}: {}", order.getId(), releaseEx.getMessage());
        }
    }

    private boolean isUnknownPaymentOutcome(Throwable ex) {
        Throwable current = ex;
        while (current != null) {
            if (current instanceof SocketTimeoutException || current instanceof ResourceAccessException) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    private String extractErrorMessage(Exception ex) {
        if (ex instanceof HttpClientErrorException httpEx) {
            String body = httpEx.getResponseBodyAsString();
            if (body != null && !body.isBlank()) {
                try {
                    JsonNode node = objectMapper.readTree(body);
                    if (node.hasNonNull("message")) {
                        return node.get("message").asText();
                    }
                } catch (Exception ignored) {
                    return body;
                }
            }
            return httpEx.getStatusText();
        }
        return ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName();
    }

    private String normalizeKey(String key) {
        return (key == null || key.isBlank()) ? null : key.trim();
    }

    @Override
    public List<OrderResponse> getAll() {
        return repository.findAll().stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    public OrderResponse getById(Long id) {
        Order order = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with id: " + id));
        return toResponse(order);
    }

    private OrderResponse toResponse(Order order) {
        return new OrderResponse(
                order.getId(),
                order.getCustomerId(),
                order.getProductId(),
                order.getQuantity(),
                order.getTotalAmount(),
                order.getStatus(),
                order.getReason(),
                order.getCreatedAt()
        );
    }
}
