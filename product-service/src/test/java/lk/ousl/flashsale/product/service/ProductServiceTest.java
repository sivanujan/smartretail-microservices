package lk.ousl.flashsale.product.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import lk.ousl.flashsale.product.dto.ProductRequest;
import lk.ousl.flashsale.product.dto.ProductResponse;
import lk.ousl.flashsale.product.exception.ResourceNotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class ProductServiceTest {

    @Autowired
    private ProductService service;

    private ProductResponse createSampleProduct() {
        return service.create(new ProductRequest(
                "Silk Saree",
                "Limited edition flash sale saree",
                new BigDecimal("49.99"),
                "https://cdn.example.com/saree.jpg"
        ));
    }

    @Test
    void createAndUpdateProductWithoutStockField() {
        ProductResponse created = createSampleProduct();
        assertThat(created.id()).isNotNull();
        assertThat(created.name()).isEqualTo("Silk Saree");
        assertThat(created.price()).isEqualByComparingTo("49.99");
        assertThat(created.servedByPort()).isNotBlank();

        ProductResponse updated = service.update(created.id(), new ProductRequest(
                "Silk Saree Gold",
                "Updated description",
                new BigDecimal("59.99"),
                "https://cdn.example.com/saree-gold.jpg"
        ));
        assertThat(updated.id()).isEqualTo(created.id());
        assertThat(updated.name()).isEqualTo("Silk Saree Gold");
        assertThat(updated.price()).isEqualByComparingTo("59.99");
    }

    @Test
    void getMissingProductThrowsResourceNotFound() {
        assertThatThrownBy(() -> service.getById(99999L))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
