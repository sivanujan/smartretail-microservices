package lk.ousl.flashsale.order.dto;

import java.math.BigDecimal;
import java.time.Instant;
import lk.ousl.flashsale.order.model.Order;

public record OrderResponse(
        Long id,
        Long customerId,
        Long productId,
        int quantity,
        BigDecimal totalAmount,
        Order.Status status,
        String reason,
        Instant createdAt
) {
}
