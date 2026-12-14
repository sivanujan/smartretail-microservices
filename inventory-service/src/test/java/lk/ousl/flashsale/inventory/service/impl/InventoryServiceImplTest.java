package lk.ousl.flashsale.inventory.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import lk.ousl.flashsale.inventory.dto.ProductDto;
import lk.ousl.flashsale.inventory.dto.ReleaseStockRequest;
import lk.ousl.flashsale.inventory.dto.ReserveStockRequest;
import lk.ousl.flashsale.inventory.dto.StockReservationResponse;
import lk.ousl.flashsale.inventory.exception.InsufficientStockException;
import lk.ousl.flashsale.inventory.exception.InvalidStockOperationException;
import lk.ousl.flashsale.inventory.model.Inventory;
import lk.ousl.flashsale.inventory.model.StockReservation;
import lk.ousl.flashsale.inventory.repository.InventoryRepository;
import lk.ousl.flashsale.inventory.repository.StockReservationRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class InventoryServiceImplTest {

    @Mock
    private InventoryRepository inventoryRepository;

    @Mock
    private StockReservationRepository reservationRepository;

    @Mock
    private ProductLookupClient productLookupClient;

    @InjectMocks
    private InventoryServiceImpl service;

    @Test
    void getAllAndReserveEdgeCases() {
        Inventory inv = new Inventory();
        inv.setProductId(10L);
        inv.setAvailableQuantity(5);
        when(inventoryRepository.findAll()).thenReturn(List.of(inv));

        assertThat(service.getAll()).hasSize(1);

        assertThatThrownBy(() -> service.reserveStock(new ReserveStockRequest(1L, 10L, 0)))
                .isInstanceOf(InvalidStockOperationException.class);

        StockReservation releasedRes = new StockReservation();
        releasedRes.setOrderId(1L);
        releasedRes.setProductId(10L);
        releasedRes.setQuantity(2);
        releasedRes.setStatus(StockReservation.Status.RELEASED);
        when(reservationRepository.findByOrderIdAndProductId(1L, 10L)).thenReturn(Optional.of(releasedRes));

        assertThatThrownBy(() -> service.reserveStock(new ReserveStockRequest(1L, 10L, 2)))
                .isInstanceOf(InvalidStockOperationException.class);

        StockReservation reservedDiff = new StockReservation();
        reservedDiff.setOrderId(2L);
        reservedDiff.setProductId(10L);
        reservedDiff.setQuantity(3);
        reservedDiff.setStatus(StockReservation.Status.RESERVED);
        when(reservationRepository.findByOrderIdAndProductId(2L, 10L)).thenReturn(Optional.of(reservedDiff));

        assertThatThrownBy(() -> service.reserveStock(new ReserveStockRequest(2L, 10L, 1)))
                .isInstanceOf(InvalidStockOperationException.class);
    }

    @Test
    void reserveWhenNoInventoryRecordThrowsInsufficientStock() {
        when(reservationRepository.findByOrderIdAndProductId(3L, 20L)).thenReturn(Optional.empty());
        when(inventoryRepository.findByProductIdForUpdate(20L)).thenReturn(Optional.empty());
        when(productLookupClient.getProduct(20L)).thenReturn(new ProductDto(20L, "Item", BigDecimal.TEN));

        assertThatThrownBy(() -> service.reserveStock(new ReserveStockRequest(3L, 20L, 1)))
                .isInstanceOf(InsufficientStockException.class);
    }

    @Test
    void releaseByOrderIdOnlyAndAlreadyReleasedBranch() {
        StockReservation alreadyReleased = new StockReservation();
        alreadyReleased.setOrderId(4L);
        alreadyReleased.setProductId(10L);
        alreadyReleased.setQuantity(2);
        alreadyReleased.setStatus(StockReservation.Status.RELEASED);

        when(reservationRepository.findByOrderId(4L)).thenReturn(List.of(alreadyReleased));
        when(inventoryRepository.findByProductId(10L)).thenReturn(Optional.empty());

        List<StockReservationResponse> res = service.releaseStock(new ReleaseStockRequest(4L, null));
        assertThat(res).hasSize(1);
        assertThat(res.get(0).availableQuantity()).isEqualTo(0);

        StockReservation reserved = new StockReservation();
        reserved.setOrderId(5L);
        reserved.setProductId(11L);
        reserved.setQuantity(2);
        reserved.setStatus(StockReservation.Status.RESERVED);
        when(reservationRepository.findByOrderId(5L)).thenReturn(List.of(reserved));
        when(inventoryRepository.findByProductIdForUpdate(11L)).thenReturn(Optional.empty());
        when(inventoryRepository.save(any(Inventory.class))).thenAnswer(i -> i.getArgument(0));
        when(reservationRepository.save(any(StockReservation.class))).thenAnswer(i -> i.getArgument(0));

        List<StockReservationResponse> res2 = service.releaseStock(new ReleaseStockRequest(5L, null));
        assertThat(res2.get(0).status()).isEqualTo("RELEASED");
        assertThat(res2.get(0).availableQuantity()).isEqualTo(2);
    }
}
