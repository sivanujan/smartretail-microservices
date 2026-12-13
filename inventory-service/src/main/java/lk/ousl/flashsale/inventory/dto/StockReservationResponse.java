package lk.ousl.flashsale.inventory.dto;

public record StockReservationResponse(
        Long orderId,
        Long productId,
        int quantity,
        String status,
        int availableQuantity
) {
}
