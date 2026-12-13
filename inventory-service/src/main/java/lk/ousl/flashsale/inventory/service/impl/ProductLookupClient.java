package lk.ousl.flashsale.inventory.service.impl;

import lk.ousl.flashsale.inventory.dto.ProductDto;
import lk.ousl.flashsale.inventory.exception.ResourceNotFoundException;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

@Component
public class ProductLookupClient {

    private final RestClient restClient;

    public ProductLookupClient(RestClient.Builder restClientBuilder) {
        this.restClient = restClientBuilder.build();
    }

    public ProductDto getProduct(Long productId) {
        try {
            ProductDto product = restClient.get()
                    .uri("http://product-service/api/products/{id}", productId)
                    .retrieve()
                    .body(ProductDto.class);
            if (product == null) {
                throw new ResourceNotFoundException("Product not found with id: " + productId);
            }
            return product;
        } catch (HttpClientErrorException.NotFound ex) {
            throw new ResourceNotFoundException("Product not found with id: " + productId);
        }
    }
}
