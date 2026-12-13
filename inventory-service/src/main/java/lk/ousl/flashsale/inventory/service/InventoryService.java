package lk.ousl.flashsale.inventory.service;

import java.util.List;
import lk.ousl.flashsale.inventory.dto.InventoryResponse;
import lk.ousl.flashsale.inventory.dto.ReleaseStockRequest;
import lk.ousl.flashsale.inventory.dto.ReserveStockRequest;
import lk.ousl.flashsale.inventory.dto.StockReservationResponse;

public interface InventoryService {

    List<InventoryResponse> getAll();

    InventoryResponse getByProductId(Long productId);

    InventoryResponse addStock(Long productId, int quantity);

    StockReservationResponse reserveStock(ReserveStockRequest request);

    List<StockReservationResponse> releaseStock(ReleaseStockRequest request);
}
