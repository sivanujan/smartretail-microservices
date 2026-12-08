package lk.ousl.flashsale.product.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import lk.ousl.flashsale.product.dto.ProductRequest;
import lk.ousl.flashsale.product.dto.ProductResponse;
import lk.ousl.flashsale.product.exception.InsufficientStockException;
import lk.ousl.flashsale.product.exception.ResourceNotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class ProductServiceTest {

    @Autowired
    private ProductService service;

    private ProductResponse createSampleProduct(int stock) {
        return service.create(new ProductRequest(
                "Silk Saree",
                "Limited edition flash sale saree",
                new BigDecimal("49.99"),
                stock,
                "https://cdn.example.com/saree.jpg"
        ));
    }

    @Test
    void reserveReducesStockAndPopulatesServedByPort() {
        ProductResponse created = createSampleProduct(10);
        ProductResponse updated = service.reserve(created.id(), 3);
        assertThat(updated.stock()).isEqualTo(7);
        assertThat(updated.servedByPort()).isNotBlank();
    }

    @Test
    void reserveFailsWhenStockIsInsufficient() {
        ProductResponse created = createSampleProduct(1);
        assertThatThrownBy(() -> service.reserve(created.id(), 5))
                .isInstanceOf(InsufficientStockException.class);
    }

    @Test
    void getMissingProductThrowsResourceNotFound() {
        assertThatThrownBy(() -> service.getById(99999L))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
