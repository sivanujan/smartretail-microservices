package lk.ousl.flashsale.product.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record ProductRequest(
        @NotBlank(message = "Product name is required") String name,
        String description,
        @NotNull(message = "Price is required") @Min(value = 0, message = "Price must be >= 0") BigDecimal price,
        @Min(value = 0, message = "Stock must be >= 0") int stock,
        String imageUrl
) {
}
