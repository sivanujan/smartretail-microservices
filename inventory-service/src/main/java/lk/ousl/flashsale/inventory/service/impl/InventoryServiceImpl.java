package lk.ousl.flashsale.inventory.service.impl;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import lk.ousl.flashsale.inventory.dto.InventoryResponse;
import lk.ousl.flashsale.inventory.dto.ReleaseStockRequest;
import lk.ousl.flashsale.inventory.dto.ReserveStockRequest;
import lk.ousl.flashsale.inventory.dto.StockReservationResponse;
import lk.ousl.flashsale.inventory.exception.InsufficientStockException;
import lk.ousl.flashsale.inventory.exception.InvalidStockOperationException;
import lk.ousl.flashsale.inventory.model.Inventory;
import lk.ousl.flashsale.inventory.model.StockReservation;
import lk.ousl.flashsale.inventory.repository.InventoryRepository;
import lk.ousl.flashsale.inventory.repository.StockReservationRepository;
import lk.ousl.flashsale.inventory.service.InventoryService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InventoryServiceImpl implements InventoryService {

    private final InventoryRepository inventoryRepository;
    private final StockReservationRepository reservationRepository;
    private final ProductLookupClient productLookupClient;

    public InventoryServiceImpl(
            InventoryRepository inventoryRepository,
            StockReservationRepository reservationRepository,
            ProductLookupClient productLookupClient
    ) {
        this.inventoryRepository = inventoryRepository;
        this.reservationRepository = reservationRepository;
        this.productLookupClient = productLookupClient;
    }

    @Override
    public List<InventoryResponse> getAll() {
        return inventoryRepository.findAll().stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    public InventoryResponse getByProductId(Long productId) {
        return inventoryRepository.findByProductId(productId)
                .map(this::toResponse)
                .orElseGet(() -> {
                    productLookupClient.getProduct(productId);
                    return new InventoryResponse(productId, 0, null);
                });
    }

    @Override
    @Transactional
    public InventoryResponse addStock(Long productId, int quantity) {
        if (quantity <= 0) {
            throw new InvalidStockOperationException("Quantity must be greater than zero");
        }
        productLookupClient.getProduct(productId);

        Inventory inventory = inventoryRepository.findByProductIdForUpdate(productId)
                .orElseGet(() -> {
                    Inventory created = new Inventory();
                    created.setProductId(productId);
                    created.setAvailableQuantity(0);
                    return created;
                });

        inventory.setAvailableQuantity(inventory.getAvailableQuantity() + quantity);
        return toResponse(inventoryRepository.save(inventory));
    }

    @Override
    @Transactional
    public StockReservationResponse reserveStock(ReserveStockRequest request) {
        if (request.quantity() == null || request.quantity() <= 0) {
            throw new InvalidStockOperationException("Quantity must be greater than zero");
        }

        Optional<StockReservation> existingOpt =
                reservationRepository.findByOrderIdAndProductId(request.orderId(), request.productId());
        if (existingOpt.isPresent()) {
            StockReservation existing = existingOpt.get();
            if (existing.getStatus() == StockReservation.Status.RELEASED) {
                throw new InvalidStockOperationException(
                        "Reservation for order " + request.orderId() + " was already released");
            }
            if (existing.getQuantity() != request.quantity()) {
                throw new InvalidStockOperationException(
                        "Order " + request.orderId() + " already reserved a different quantity for product "
                                + request.productId());
            }
            int currentQty = inventoryRepository.findByProductId(request.productId())
                    .map(Inventory::getAvailableQuantity)
                    .orElse(0);
            return toReservationResponse(existing, currentQty);
        }

        Inventory inventory = inventoryRepository.findByProductIdForUpdate(request.productId())
                .orElseGet(() -> {
                    productLookupClient.getProduct(request.productId());
                    throw new InsufficientStockException(
                            "Insufficient stock for product id: " + request.productId()
                                    + ". Available: 0, requested: " + request.quantity());
                });

        if (inventory.getAvailableQuantity() < request.quantity()) {
            throw new InsufficientStockException(
                    "Insufficient stock for product id: " + request.productId()
                            + ". Available: " + inventory.getAvailableQuantity()
                            + ", requested: " + request.quantity());
        }

        inventory.setAvailableQuantity(inventory.getAvailableQuantity() - request.quantity());
        Inventory savedInventory = inventoryRepository.save(inventory);

        StockReservation reservation = new StockReservation();
        reservation.setOrderId(request.orderId());
        reservation.setProductId(request.productId());
        reservation.setQuantity(request.quantity());
        reservation.setStatus(StockReservation.Status.RESERVED);
        StockReservation savedReservation = reservationRepository.save(reservation);

        return toReservationResponse(savedReservation, savedInventory.getAvailableQuantity());
    }

    @Override
    @Transactional
    public List<StockReservationResponse> releaseStock(ReleaseStockRequest request) {
        List<StockReservation> reservations = request.productId() != null
                ? reservationRepository.findByOrderIdAndProductId(request.orderId(), request.productId())
                        .map(List::of)
                        .orElse(List.of())
                : reservationRepository.findByOrderId(request.orderId());

        List<StockReservationResponse> responses = new ArrayList<>();
        for (StockReservation reservation : reservations) {
            if (reservation.getStatus() == StockReservation.Status.RESERVED) {
                Inventory inventory = inventoryRepository.findByProductIdForUpdate(reservation.getProductId())
                        .orElseGet(() -> {
                            Inventory created = new Inventory();
                            created.setProductId(reservation.getProductId());
                            created.setAvailableQuantity(0);
                            return created;
                        });
                inventory.setAvailableQuantity(inventory.getAvailableQuantity() + reservation.getQuantity());
                Inventory savedInventory = inventoryRepository.save(inventory);

                reservation.setStatus(StockReservation.Status.RELEASED);
                StockReservation savedReservation = reservationRepository.save(reservation);
                responses.add(toReservationResponse(savedReservation, savedInventory.getAvailableQuantity()));
            } else {
                int currentQty = inventoryRepository.findByProductId(reservation.getProductId())
                        .map(Inventory::getAvailableQuantity)
                        .orElse(0);
                responses.add(toReservationResponse(reservation, currentQty));
            }
        }
        return responses;
    }

    private InventoryResponse toResponse(Inventory inventory) {
        return new InventoryResponse(
                inventory.getProductId(),
                inventory.getAvailableQuantity(),
                inventory.getUpdatedAt()
        );
    }

    private StockReservationResponse toReservationResponse(StockReservation reservation, int availableQuantity) {
        return new StockReservationResponse(
                reservation.getOrderId(),
                reservation.getProductId(),
                reservation.getQuantity(),
                reservation.getStatus().name(),
                availableQuantity
        );
    }
}
