package lk.ousl.flashsale.payment.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record PaymentResponse(
        Long id,
        Long orderId,
        BigDecimal amount,
        String method,
        String status,
        Instant createdAt
) {
}
