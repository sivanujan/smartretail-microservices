package lk.ousl.flashsale.inventory.dto;

import jakarta.validation.constraints.NotNull;

public record ReleaseStockRequest(
        @NotNull(message = "Order ID is required") Long orderId,
        Long productId
) {
}
