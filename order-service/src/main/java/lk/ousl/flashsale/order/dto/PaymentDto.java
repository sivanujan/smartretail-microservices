package lk.ousl.flashsale.order.dto;

import java.math.BigDecimal;

public record PaymentDto(
        Long id,
        Long orderId,
        BigDecimal amount,
        String status
) {
}
