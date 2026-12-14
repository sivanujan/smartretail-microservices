package lk.ousl.flashsale.product.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import lk.ousl.flashsale.product.dto.ProductRequest;
import lk.ousl.flashsale.product.dto.ProductResponse;
import lk.ousl.flashsale.product.exception.ResourceNotFoundException;
import lk.ousl.flashsale.product.model.Product;
import lk.ousl.flashsale.product.repository.ProductRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.env.Environment;

@ExtendWith(MockitoExtension.class)
class ProductServiceImplTest {

    @Mock
    private ProductRepository repository;

    @Mock
    private Environment environment;

    @InjectMocks
    private ProductServiceImpl service;

    @Test
    void getAllGetByIdCreateUpdateAndDelete() {
        Product product = new Product();
        product.setId(1L);
        product.setName("Silk Saree");
        product.setDescription("Flash sale");
        product.setPrice(new BigDecimal("49.99"));
        product.setImageUrl("https://cdn.example.com/s.jpg");

        when(environment.getProperty("local.server.port")).thenReturn(null);
        when(environment.getProperty("server.port", "8081")).thenReturn("8081");
        when(repository.findAll()).thenReturn(List.of(product));
        when(repository.findById(1L)).thenReturn(Optional.of(product));
        when(repository.save(any(Product.class))).thenReturn(product);

        List<ProductResponse> all = service.getAll();
        assertThat(all).hasSize(1);
        assertThat(all.get(0).servedByPort()).isEqualTo("8081");

        ProductResponse byId = service.getById(1L);
        assertThat(byId.name()).isEqualTo("Silk Saree");

        ProductRequest req = new ProductRequest("Silk Saree", "Flash sale", new BigDecimal("49.99"), "https://cdn.example.com/s.jpg");
        assertThat(service.create(req).id()).isEqualTo(1L);
        assertThat(service.update(1L, req).id()).isEqualTo(1L);

        service.delete(1L);
        verify(repository).delete(product);
    }

    @Test
    void deleteMissingProductThrowsNotFound() {
        when(repository.findById(99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.delete(99L))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
