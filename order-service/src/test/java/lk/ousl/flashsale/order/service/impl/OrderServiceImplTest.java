package lk.ousl.flashsale.order.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import lk.ousl.flashsale.order.dto.*;
import lk.ousl.flashsale.order.exception.ResourceNotFoundException;
import lk.ousl.flashsale.order.model.Order;
import lk.ousl.flashsale.order.repository.OrderRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.HttpClientErrorException;

@ExtendWith(MockitoExtension.class)
class OrderServiceImplTest {

    @Mock
    private OrderRepository repository;

    @Mock
    private RemoteServiceClient remoteClient;

    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();

    @InjectMocks
    private OrderServiceImpl service;

    @Test
    void getAllAndGetByIdAndMissingOrder() {
        Order order = new Order();
        order.setId(1L);
        order.setCustomerId(1L);
        order.setProductId(10L);
        order.setQuantity(2);
        order.setTotalAmount(new BigDecimal("100.00"));
        order.setStatus(Order.Status.CONFIRMED);
        order.setReason("Order confirmed");

        when(repository.findAll()).thenReturn(List.of(order));
        when(repository.findById(1L)).thenReturn(Optional.of(order));
        when(repository.findById(99L)).thenReturn(Optional.empty());

        assertThat(service.getAll()).hasSize(1);
        assertThat(service.getById(1L).status()).isEqualTo(Order.Status.CONFIRMED);
        assertThatThrownBy(() -> service.getById(99L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void idempotentRejectedOrderReturnsImmediately() {
        Order rejected = new Order();
        rejected.setId(5L);
        rejected.setStatus(Order.Status.REJECTED);
        rejected.setReason("Out of stock");

        when(repository.findByIdempotencyKey("rej-1")).thenReturn(Optional.of(rejected));

        OrderResponse res = service.placeOrder(new OrderRequest(1L, 10L, 1, "CARD", "  rej-1  "));
        assertThat(res.id()).isEqualTo(5L);
        assertThat(res.status()).isEqualTo(Order.Status.REJECTED);
    }

    @Test
    void customerLookupNonJsonErrorRejectsOrder() {
        when(repository.save(any(Order.class))).thenAnswer(inv -> {
            Order o = inv.getArgument(0);
            if (o.getId() == null) {
                o.setId(10L);
            }
            return o;
        });
        when(remoteClient.getCustomer(99L)).thenThrow(HttpClientErrorException.create(
                HttpStatus.NOT_FOUND,
                "Not Found",
                HttpHeaders.EMPTY,
                "plain error text".getBytes(StandardCharsets.UTF_8),
                StandardCharsets.UTF_8
        ));

        OrderResponse res = service.placeOrder(new OrderRequest(99L, 10L, 1, null));
        assertThat(res.status()).isEqualTo(Order.Status.REJECTED);
        assertThat(res.reason()).isEqualTo("plain error text");
    }

    @Test
    void paymentFailedStatusAndReleaseExceptionStillRejectsOrder() {
        when(repository.save(any(Order.class))).thenAnswer(inv -> {
            Order o = inv.getArgument(0);
            if (o.getId() == null) {
                o.setId(11L);
            }
            return o;
        });
        when(remoteClient.getCustomer(1L)).thenReturn(new CustomerDto(1L, "Nimali", "n@example.com"));
        when(remoteClient.getProduct(10L)).thenReturn(new ProductDto(10L, "Saree", new BigDecimal("50.00")));
        when(remoteClient.reserveInventory(11L, 10L, 1))
                .thenReturn(new StockReservationDto(11L, 10L, 1, "RESERVED", 9));
        when(remoteClient.createPayment(any(PaymentRequest.class)))
                .thenReturn(new PaymentDto(1L, 11L, new BigDecimal("50.00"), "FAILED"));
        when(remoteClient.releaseInventory(11L, 10L)).thenThrow(new RuntimeException("inventory down"));

        OrderResponse res = service.placeOrder(new OrderRequest(1L, 10L, 1, " "));
        assertThat(res.status()).isEqualTo(Order.Status.REJECTED);
        assertThat(res.reason()).isEqualTo("Payment failed");
    }
}
