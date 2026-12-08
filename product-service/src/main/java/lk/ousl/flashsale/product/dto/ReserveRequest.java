package lk.ousl.flashsale.product.dto;

import jakarta.validation.constraints.Min;

public record ReserveRequest(
        @Min(value = 1, message = "Quantity must be at least 1") int quantity
) {
}
