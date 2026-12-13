package lk.ousl.flashsale.inventory.dto;

import java.time.Instant;

public record InventoryResponse(
        Long productId,
        int availableQuantity,
        Instant updatedAt
) {
}
