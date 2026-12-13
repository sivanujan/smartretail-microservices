package lk.ousl.flashsale.inventory.controller;

import jakarta.validation.Valid;
import java.util.List;
import lk.ousl.flashsale.inventory.dto.AddStockRequest;
import lk.ousl.flashsale.inventory.dto.InventoryResponse;
import lk.ousl.flashsale.inventory.dto.ReleaseStockRequest;
import lk.ousl.flashsale.inventory.dto.ReserveStockRequest;
import lk.ousl.flashsale.inventory.dto.StockReservationResponse;
import lk.ousl.flashsale.inventory.service.InventoryService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/inventory")
public class InventoryController {

    private final InventoryService service;

    public InventoryController(InventoryService service) {
        this.service = service;
    }

    @GetMapping
    public List<InventoryResponse> list() {
        return service.getAll();
    }

    @GetMapping("/{productId}")
    public InventoryResponse getByProductId(@PathVariable Long productId) {
        return service.getByProductId(productId);
    }

    @PostMapping("/{productId}/add")
    public InventoryResponse addStock(@PathVariable Long productId, @Valid @RequestBody AddStockRequest request) {
        return service.addStock(productId, request.quantity());
    }

    @PostMapping("/reserve")
    public StockReservationResponse reserve(@Valid @RequestBody ReserveStockRequest request) {
        return service.reserveStock(request);
    }

    @PostMapping("/release")
    public List<StockReservationResponse> release(@Valid @RequestBody ReleaseStockRequest request) {
        return service.releaseStock(request);
    }
}
