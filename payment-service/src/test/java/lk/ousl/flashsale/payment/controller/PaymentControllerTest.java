package lk.ousl.flashsale.payment.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import lk.ousl.flashsale.payment.dto.PaymentRequest;
import lk.ousl.flashsale.payment.dto.PaymentResponse;
import lk.ousl.flashsale.payment.service.PaymentService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(PaymentController.class)
class PaymentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PaymentService service;

    @Test
    void createAndRetrievePayment() throws Exception {
        PaymentResponse sample = new PaymentResponse(
                1L, 101L, new BigDecimal("99.98"), "CARD", "SUCCESS", Instant.now());
        when(service.process(any(PaymentRequest.class))).thenReturn(sample);
        when(service.getById(1L)).thenReturn(sample);
        when(service.getByOrderId(101L)).thenReturn(sample);

        mockMvc.perform(post("/api/payments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"orderId":101,"amount":99.98,"method":"CARD"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("SUCCESS"));

        mockMvc.perform(get("/api/payments/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderId").value(101));

        mockMvc.perform(get("/api/payments/order/101"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1));
    }
}
