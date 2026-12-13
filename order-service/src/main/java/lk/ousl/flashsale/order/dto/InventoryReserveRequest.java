package lk.ousl.flashsale.order.dto;

public record InventoryReserveRequest(
        Long orderId,
        Long productId,
        int quantity
) {
}
