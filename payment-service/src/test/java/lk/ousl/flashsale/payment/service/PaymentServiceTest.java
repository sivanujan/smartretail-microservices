package lk.ousl.flashsale.payment.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import lk.ousl.flashsale.payment.dto.PaymentRequest;
import lk.ousl.flashsale.payment.dto.PaymentResponse;
import lk.ousl.flashsale.payment.exception.PaymentFailedException;
import lk.ousl.flashsale.payment.exception.ResourceNotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class PaymentServiceTest {

    @Autowired
    private PaymentService service;

    @Test
    void processPaymentSimulatesSuccessAndFindsByOrderId() {
        PaymentResponse payment = service.process(new PaymentRequest(101L, new BigDecimal("99.98"), "CARD"));
        assertThat(payment.id()).isNotNull();
        assertThat(payment.status()).isEqualTo("SUCCESS");

        PaymentResponse fetched = service.getByOrderId(101L);
        assertThat(fetched.id()).isEqualTo(payment.id());

        // Idempotent retry for same orderId returns same payment without duplicate charge
        PaymentResponse retried = service.process(new PaymentRequest(101L, new BigDecimal("99.98"), "CARD"));
        assertThat(retried.id()).isEqualTo(payment.id());
    }

    @Test
    void processPaymentDeclinedThrowsPaymentFailed() {
        assertThatThrownBy(() -> service.process(new PaymentRequest(102L, new BigDecimal("50.00"), "FAIL")))
                .isInstanceOf(PaymentFailedException.class);
    }

    @Test
    void getMissingPaymentThrowsNotFound() {
        assertThatThrownBy(() -> service.getById(99999L))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
