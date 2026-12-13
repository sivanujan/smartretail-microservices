package lk.ousl.flashsale.inventory.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import lk.ousl.flashsale.inventory.dto.InventoryResponse;
import lk.ousl.flashsale.inventory.dto.ProductDto;
import lk.ousl.flashsale.inventory.dto.ReleaseStockRequest;
import lk.ousl.flashsale.inventory.dto.ReserveStockRequest;
import lk.ousl.flashsale.inventory.dto.StockReservationResponse;
import lk.ousl.flashsale.inventory.exception.InsufficientStockException;
import lk.ousl.flashsale.inventory.exception.InvalidStockOperationException;
import lk.ousl.flashsale.inventory.exception.ResourceNotFoundException;
import lk.ousl.flashsale.inventory.service.impl.ProductLookupClient;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest
class InventoryServiceTest {

    @Autowired
    private InventoryService service;

    @MockitoBean
    private ProductLookupClient productLookupClient;

    @Test
    void addReserveIdempotentAndReleaseFlow() {
        when(productLookupClient.getProduct(100L))
                .thenReturn(new ProductDto(100L, "Silk Saree", new BigDecimal("49.99")));

        InventoryResponse initial = service.getByProductId(100L);
        assertThat(initial.availableQuantity()).isEqualTo(0);

        InventoryResponse added = service.addStock(100L, 10);
        assertThat(added.availableQuantity()).isEqualTo(10);

        StockReservationResponse reserved = service.reserveStock(new ReserveStockRequest(1L, 100L, 2));
        assertThat(reserved.availableQuantity()).isEqualTo(8);
        assertThat(reserved.status()).isEqualTo("RESERVED");

        // Idempotent retry with same orderId and productId must not deduct twice
        StockReservationResponse retry = service.reserveStock(new ReserveStockRequest(1L, 100L, 2));
        assertThat(retry.availableQuantity()).isEqualTo(8);
        assertThat(service.getByProductId(100L).availableQuantity()).isEqualTo(8);

        // Release restores stock
        List<StockReservationResponse> released = service.releaseStock(new ReleaseStockRequest(1L, 100L));
        assertThat(released).hasSize(1);
        assertThat(released.get(0).status()).isEqualTo("RELEASED");
        assertThat(service.getByProductId(100L).availableQuantity()).isEqualTo(10);
    }

    @Test
    void reserveFailsWhenStockIsInsufficient() {
        when(productLookupClient.getProduct(101L))
                .thenReturn(new ProductDto(101L, "Limited Watch", new BigDecimal("99.99")));
        service.addStock(101L, 3);

        assertThatThrownBy(() -> service.reserveStock(new ReserveStockRequest(10L, 101L, 5)))
                .isInstanceOf(InsufficientStockException.class);
        assertThat(service.getByProductId(101L).availableQuantity()).isEqualTo(3);
    }

    @Test
    void addStockRejectsUnknownProductAndInvalidQuantity() {
        when(productLookupClient.getProduct(999L))
                .thenThrow(new ResourceNotFoundException("Product not found with id: 999"));

        assertThatThrownBy(() -> service.addStock(999L, 5))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.addStock(101L, 0))
                .isInstanceOf(InvalidStockOperationException.class);
    }

    @Test
    void concurrentLastUnitPurchaseAllowsOnlyOneSuccess() throws Exception {
        when(productLookupClient.getProduct(102L))
                .thenReturn(new ProductDto(102L, "Last Unit Item", new BigDecimal("25.00")));
        service.addStock(102L, 1);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        Callable<Boolean> task1 = () -> {
            try {
                service.reserveStock(new ReserveStockRequest(201L, 102L, 1));
                return true;
            } catch (InsufficientStockException ex) {
                return false;
            }
        };
        Callable<Boolean> task2 = () -> {
            try {
                service.reserveStock(new ReserveStockRequest(202L, 102L, 1));
                return true;
            } catch (InsufficientStockException ex) {
                return false;
            }
        };

        List<Future<Boolean>> results = pool.invokeAll(List.of(task1, task2));
        pool.shutdown();

        long successes = results.stream().filter(f -> {
            try {
                return f.get();
            } catch (Exception e) {
                return false;
            }
        }).count();

        assertThat(successes).isEqualTo(1);
        assertThat(service.getByProductId(102L).availableQuantity()).isEqualTo(0);
    }
}
