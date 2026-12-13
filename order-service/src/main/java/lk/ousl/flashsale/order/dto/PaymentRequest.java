package lk.ousl.flashsale.order.dto;

import java.math.BigDecimal;

public record PaymentRequest(
        Long orderId,
        BigDecimal amount,
        String method
) {
}
