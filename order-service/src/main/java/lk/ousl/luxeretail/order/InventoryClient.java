package lk.ousl.luxeretail.order;

import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/** Calls inventory-service over HTTP to reserve stock. */
@Component
public class InventoryClient {

    private final RestClient restClient;

    public InventoryClient(@Value("${inventory.base-url}") String baseUrl) {
        this.restClient = RestClient.builder().baseUrl(baseUrl).build();
    }

    /** Returns true if the stock was reserved, false if inventory refused (e.g. out of stock). */
    public boolean reserve(Long productId, int quantity) {
        return Boolean.TRUE.equals(restClient.post()
                .uri("/api/products/{id}/reserve", productId)
                .body(Map.of("quantity", quantity))
                .exchange((request, response) -> !response.getStatusCode().isError()));
    }
}
