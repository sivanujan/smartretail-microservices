package lk.ousl.luxeretail.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest
class OrderServiceTest {

    @Autowired
    private OrderService orderService;

    @MockitoBean
    private InventoryClient inventoryClient;

    @Test
    void orderIsConfirmedWhenStockIsReserved() {
        when(inventoryClient.reserve(anyLong(), anyInt())).thenReturn(true);
        CustomerOrder order = orderService.place(new OrderRequest(1L, 2, "buyer@example.com"));
        assertThat(order.getStatus()).isEqualTo(CustomerOrder.Status.CONFIRMED);
    }

    @Test
    void orderIsRejectedWhenOutOfStock() {
        when(inventoryClient.reserve(anyLong(), anyInt())).thenReturn(false);
        CustomerOrder order = orderService.place(new OrderRequest(1L, 2, "buyer@example.com"));
        assertThat(order.getStatus()).isEqualTo(CustomerOrder.Status.REJECTED);
    }
}
