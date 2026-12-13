package lk.ousl.flashsale.order.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import lk.ousl.flashsale.order.dto.*;
import lk.ousl.flashsale.order.model.Order;
import lk.ousl.flashsale.order.service.impl.RemoteServiceClient;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.ResourceAccessException;

@SpringBootTest
class OrderServiceTest {

    @Autowired
    private OrderService service;

    @MockitoBean
    private RemoteServiceClient remoteClient;

    @Test
    void placeOrderConfirmsAndIsIdempotentOnRetry() {
        when(remoteClient.getCustomer(1L)).thenReturn(new CustomerDto(1L, "Nimali", "nimali@example.com"));
        when(remoteClient.getProduct(10L)).thenReturn(new ProductDto(10L, "Silk Saree", new BigDecimal("50.00")));
        when(remoteClient.reserveInventory(anyLong(), eq(10L), eq(2)))
                .thenReturn(new StockReservationDto(1L, 10L, 2, "RESERVED", 8));
        when(remoteClient.createPayment(any(PaymentRequest.class)))
                .thenReturn(new PaymentDto(1L, 1L, new BigDecimal("100.00"), "SUCCESS"));

        OrderRequest request = new OrderRequest(1L, 10L, 2, "CARD", "idem-confirm-1");
        OrderResponse first = service.placeOrder(request);
        assertThat(first.status()).isEqualTo(Order.Status.CONFIRMED);
        assertThat(first.totalAmount()).isEqualByComparingTo("100.00");

        OrderResponse retry = service.placeOrder(request);
        assertThat(retry.id()).isEqualTo(first.id());
        assertThat(retry.status()).isEqualTo(Order.Status.CONFIRMED);

        verify(remoteClient, times(1)).reserveInventory(eq(first.id()), eq(10L), eq(2));
        verify(remoteClient, times(1)).createPayment(any(PaymentRequest.class));
    }

    @Test
    void placeOrderRejectsWithoutChargingWhenStockIsInsufficient() {
        when(remoteClient.getCustomer(1L)).thenReturn(new CustomerDto(1L, "Nimali", "nimali@example.com"));
        when(remoteClient.getProduct(10L)).thenReturn(new ProductDto(10L, "Silk Saree", new BigDecimal("50.00")));
        when(remoteClient.reserveInventory(anyLong(), eq(10L), eq(5)))
                .thenThrow(HttpClientErrorException.create(
                        HttpStatus.CONFLICT,
                        "Conflict",
                        HttpHeaders.EMPTY,
                        "{\"message\":\"Insufficient stock for product id: 10\"}".getBytes(StandardCharsets.UTF_8),
                        StandardCharsets.UTF_8
                ));

        OrderResponse order = service.placeOrder(new OrderRequest(1L, 10L, 5, "CARD"));
        assertThat(order.status()).isEqualTo(Order.Status.REJECTED);
        assertThat(order.reason()).contains("Insufficient stock");
        verify(remoteClient, never()).createPayment(any());
    }

    @Test
    void placeOrderReleasesStockWhenPaymentFails() {
        when(remoteClient.getCustomer(1L)).thenReturn(new CustomerDto(1L, "Nimali", "nimali@example.com"));
        when(remoteClient.getProduct(10L)).thenReturn(new ProductDto(10L, "Silk Saree", new BigDecimal("50.00")));
        when(remoteClient.reserveInventory(anyLong(), eq(10L), eq(2)))
                .thenReturn(new StockReservationDto(1L, 10L, 2, "RESERVED", 8));
        when(remoteClient.createPayment(any(PaymentRequest.class)))
                .thenThrow(HttpClientErrorException.create(
                        HttpStatus.PAYMENT_REQUIRED,
                        "Payment Required",
                        HttpHeaders.EMPTY,
                        "{\"message\":\"Payment declined\"}".getBytes(StandardCharsets.UTF_8),
                        StandardCharsets.UTF_8
                ));
        when(remoteClient.releaseInventory(anyLong(), eq(10L))).thenReturn(List.of());

        OrderResponse order = service.placeOrder(new OrderRequest(1L, 10L, 2, "FAIL"));
        assertThat(order.status()).isEqualTo(Order.Status.REJECTED);
        assertThat(order.reason()).contains("Payment declined");
        verify(remoteClient, times(1)).releaseInventory(eq(order.id()), eq(10L));
    }

    @Test
    void paymentTimeoutKeepsPendingAndRetryCompletesWithoutDoubleDeduction() {
        when(remoteClient.getCustomer(1L)).thenReturn(new CustomerDto(1L, "Nimali", "nimali@example.com"));
        when(remoteClient.getProduct(10L)).thenReturn(new ProductDto(10L, "Silk Saree", new BigDecimal("50.00")));
        when(remoteClient.reserveInventory(anyLong(), eq(10L), eq(1)))
                .thenReturn(new StockReservationDto(1L, 10L, 1, "RESERVED", 9));
        when(remoteClient.createPayment(any(PaymentRequest.class)))
                .thenThrow(new ResourceAccessException("I/O error", new SocketTimeoutException("Read timed out")))
                .thenReturn(new PaymentDto(5L, 1L, new BigDecimal("50.00"), "SUCCESS"));

        OrderRequest request = new OrderRequest(1L, 10L, 1, "CARD", "idem-timeout-1");
        OrderResponse first = service.placeOrder(request);
        assertThat(first.status()).isEqualTo(Order.Status.PENDING);

        OrderResponse retried = service.placeOrder(request);
        assertThat(retried.id()).isEqualTo(first.id());
        assertThat(retried.status()).isEqualTo(Order.Status.CONFIRMED);

        verify(remoteClient, times(1)).reserveInventory(eq(first.id()), eq(10L), anyInt());
        verify(remoteClient, times(2)).createPayment(any(PaymentRequest.class));
        verify(remoteClient, never()).releaseInventory(anyLong(), anyLong());
    }
}
