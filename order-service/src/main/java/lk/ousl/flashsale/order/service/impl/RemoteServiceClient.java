package lk.ousl.flashsale.order.service.impl;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import java.util.List;
import lk.ousl.flashsale.order.dto.*;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

@Component
public class RemoteServiceClient {

    private final RestClient restClient;

    public RemoteServiceClient(RestClient.Builder restClientBuilder) {
        this.restClient = restClientBuilder.build();
    }

    @CircuitBreaker(name = "customerService", fallbackMethod = "customerFallback")
    public CustomerDto getCustomer(Long customerId) {
        return restClient.get()
                .uri("http://customer-service/api/customers/{id}", customerId)
                .retrieve()
                .body(CustomerDto.class);
    }

    private CustomerDto customerFallback(Long customerId, Throwable ex) {
        if (ex instanceof HttpClientErrorException httpEx) {
            throw httpEx;
        }
        throw new IllegalStateException("Customer validation failed: " + ex.getMessage(), ex);
    }

    @CircuitBreaker(name = "productService", fallbackMethod = "productFallback")
    public ProductDto getProduct(Long productId) {
        return restClient.get()
                .uri("http://product-service/api/products/{id}", productId)
                .retrieve()
                .body(ProductDto.class);
    }

    private ProductDto productFallback(Long productId, Throwable ex) {
        if (ex instanceof HttpClientErrorException httpEx) {
            throw httpEx;
        }
        throw new IllegalStateException("Product lookup failed: " + ex.getMessage(), ex);
    }

    @CircuitBreaker(name = "inventoryService", fallbackMethod = "reserveFallback")
    public StockReservationDto reserveInventory(Long orderId, Long productId, int quantity) {
        return restClient.post()
                .uri("http://inventory-service/api/inventory/reserve")
                .body(new InventoryReserveRequest(orderId, productId, quantity))
                .retrieve()
                .body(StockReservationDto.class);
    }

    private StockReservationDto reserveFallback(Long orderId, Long productId, int quantity, Throwable ex) {
        if (ex instanceof HttpClientErrorException httpEx) {
            throw httpEx;
        }
        throw new IllegalStateException("Stock reservation failed: " + ex.getMessage(), ex);
    }

    @CircuitBreaker(name = "inventoryService", fallbackMethod = "releaseFallback")
    public List<StockReservationDto> releaseInventory(Long orderId, Long productId) {
        return restClient.post()
                .uri("http://inventory-service/api/inventory/release")
                .body(new InventoryReleaseRequest(orderId, productId))
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});
    }

    private List<StockReservationDto> releaseFallback(Long orderId, Long productId, Throwable ex) {
        if (ex instanceof HttpClientErrorException httpEx) {
            throw httpEx;
        }
        throw new IllegalStateException("Stock release failed: " + ex.getMessage(), ex);
    }

    @CircuitBreaker(name = "paymentService", fallbackMethod = "paymentFallback")
    public PaymentDto createPayment(PaymentRequest request) {
        return restClient.post()
                .uri("http://payment-service/api/payments")
                .body(request)
                .retrieve()
                .body(PaymentDto.class);
    }

    private PaymentDto paymentFallback(PaymentRequest request, Throwable ex) {
        if (ex instanceof HttpClientErrorException httpEx) {
            throw httpEx;
        }
        if (ex instanceof RuntimeException runtimeEx) {
            throw runtimeEx;
        }
        throw new IllegalStateException("Payment processing failed: " + ex.getMessage(), ex);
    }
}
