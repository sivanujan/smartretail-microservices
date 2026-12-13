package lk.ousl.flashsale.order.dto;

public record StockReservationDto(
        Long orderId,
        Long productId,
        int quantity,
        String status,
        int availableQuantity
) {
}
