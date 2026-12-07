package lk.ousl.luxeretail.inventory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.web.server.ResponseStatusException;

@SpringBootTest
class InventoryServiceTest {

    @Autowired
    private ProductRepository repository;

    @Autowired
    private InventoryService service;

    private Product newProduct(int stock) {
        Product p = new Product();
        p.setName("Silk Saree");
        p.setPrice(new BigDecimal("49.99"));
        p.setStock(stock);
        return repository.save(p);
    }

    @Test
    void reserveReducesStock() {
        Product p = newProduct(10);
        Product updated = service.reserve(p.getId(), 3);
        assertThat(updated.getStock()).isEqualTo(7);
    }

    @Test
    void reserveFailsWhenStockIsInsufficient() {
        Product p = newProduct(1);
        Long id = p.getId();
        assertThatThrownBy(() -> service.reserve(id, 5))
                .isInstanceOf(ResponseStatusException.class);
    }
}
