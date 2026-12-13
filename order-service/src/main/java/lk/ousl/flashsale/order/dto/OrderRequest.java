package lk.ousl.flashsale.order.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record OrderRequest(
        @NotNull(message = "Customer ID is required") Long customerId,
        @NotNull(message = "Product ID is required") Long productId,
        @Min(value = 1, message = "Quantity must be at least 1") int quantity,
        String paymentMethod,
        String idempotencyKey
) {
    public OrderRequest(Long customerId, Long productId, int quantity, String paymentMethod) {
        this(customerId, productId, quantity, paymentMethod, null);
    }
}
