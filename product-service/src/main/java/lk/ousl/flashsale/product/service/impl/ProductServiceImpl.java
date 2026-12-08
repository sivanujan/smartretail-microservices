package lk.ousl.flashsale.product.service.impl;

import java.util.List;
import lk.ousl.flashsale.product.dto.ProductRequest;
import lk.ousl.flashsale.product.dto.ProductResponse;
import lk.ousl.flashsale.product.exception.InsufficientStockException;
import lk.ousl.flashsale.product.exception.ResourceNotFoundException;
import lk.ousl.flashsale.product.model.Product;
import lk.ousl.flashsale.product.repository.ProductRepository;
import lk.ousl.flashsale.product.service.ProductService;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProductServiceImpl implements ProductService {

    private final ProductRepository repository;
    private final Environment environment;

    public ProductServiceImpl(ProductRepository repository, Environment environment) {
        this.repository = repository;
        this.environment = environment;
    }

    @Override
    public List<ProductResponse> getAll() {
        return repository.findAll().stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    public ProductResponse getById(Long id) {
        return toResponse(findProduct(id));
    }

    @Override
    @Transactional
    public ProductResponse create(ProductRequest request) {
        Product product = new Product();
        applyRequest(product, request);
        return toResponse(repository.save(product));
    }

    @Override
    @Transactional
    public ProductResponse update(Long id, ProductRequest request) {
        Product product = findProduct(id);
        applyRequest(product, request);
        return toResponse(repository.save(product));
    }

    @Override
    @Transactional
    public void delete(Long id) {
        Product product = findProduct(id);
        repository.delete(product);
    }

    /** Reduces stock for a flash-sale order. Fails with 409 if there is not enough stock. */
    @Override
    @Transactional
    public ProductResponse reserve(Long id, int quantity) {
        Product product = findProduct(id);
        if (product.getStock() < quantity) {
            throw new InsufficientStockException("Insufficient stock for product id: " + id);
        }
        product.setStock(product.getStock() - quantity);
        return toResponse(repository.save(product));
    }

    private Product findProduct(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with id: " + id));
    }

    private void applyRequest(Product product, ProductRequest request) {
        product.setName(request.name());
        product.setDescription(request.description());
        product.setPrice(request.price());
        product.setStock(request.stock());
        product.setImageUrl(request.imageUrl());
    }

    private ProductResponse toResponse(Product product) {
        String port = environment.getProperty("local.server.port");
        if (port == null) {
            port = environment.getProperty("server.port", "8081");
        }
        return new ProductResponse(
                product.getId(),
                product.getName(),
                product.getDescription(),
                product.getPrice(),
                product.getStock(),
                product.getImageUrl(),
                product.getVersion(),
                port
        );
    }
}
