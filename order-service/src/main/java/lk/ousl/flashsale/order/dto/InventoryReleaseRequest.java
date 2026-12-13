package lk.ousl.flashsale.order.dto;

public record InventoryReleaseRequest(
        Long orderId,
        Long productId
) {
}
