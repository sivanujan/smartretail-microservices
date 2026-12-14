package lk.ousl.flashsale.order.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import lk.ousl.flashsale.order.dto.OrderRequest;
import lk.ousl.flashsale.order.dto.OrderResponse;
import lk.ousl.flashsale.order.model.Order;
import lk.ousl.flashsale.order.service.OrderService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(OrderController.class)
class OrderControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private OrderService service;

    @Test
    void placeOrderReturns201ForConfirmedAnd409ForRejectedAnd202ForPending() throws Exception {
        OrderResponse confirmed = new OrderResponse(
                1L, 1L, 10L, 2, new BigDecimal("100.00"), Order.Status.CONFIRMED, "Order confirmed", Instant.now());
        OrderResponse rejected = new OrderResponse(
                2L, 1L, 10L, 5, BigDecimal.ZERO, Order.Status.REJECTED, "Insufficient stock", Instant.now());
        OrderResponse pending = new OrderResponse(
                3L, 1L, 10L, 1, new BigDecimal("50.00"), Order.Status.PENDING, "Payment pending", Instant.now());

        when(service.placeOrder(any(OrderRequest.class)))
                .thenReturn(confirmed)
                .thenReturn(rejected)
                .thenReturn(pending);

        mockMvc.perform(post("/api/orders")
                        .header("Idempotency-Key", "key-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"customerId":1,"productId":10,"quantity":2,"paymentMethod":"CARD"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));

        mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"customerId":1,"productId":10,"quantity":5,"paymentMethod":"CARD"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value("REJECTED"));

        mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"customerId":1,"productId":10,"quantity":1,"paymentMethod":"CARD","idempotencyKey":"key-3"}
                                """))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void listAndGetOrder() throws Exception {
        OrderResponse sample = new OrderResponse(
                1L, 1L, 10L, 2, new BigDecimal("100.00"), Order.Status.CONFIRMED, "Order confirmed", Instant.now());
        when(service.getAll()).thenReturn(List.of(sample));
        when(service.getById(1L)).thenReturn(sample);

        mockMvc.perform(get("/api/orders"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1));

        mockMvc.perform(get("/api/orders/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));
    }
}
