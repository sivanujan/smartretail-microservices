package lk.ousl.flashsale.inventory.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withResourceNotFound;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.math.BigDecimal;
import lk.ousl.flashsale.inventory.dto.ProductDto;
import lk.ousl.flashsale.inventory.exception.ResourceNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class ProductLookupClientTest {

    private MockRestServiceServer server;
    private ProductLookupClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new ProductLookupClient(builder);
    }

    @Test
    void getProductReturnsDto() {
        server.expect(requestTo("http://product-service/api/products/10"))
                .andRespond(withSuccess("{\"id\":10,\"name\":\"Silk Saree\",\"price\":49.99}", MediaType.APPLICATION_JSON));

        ProductDto product = client.getProduct(10L);
        assertThat(product.id()).isEqualTo(10L);
        assertThat(product.price()).isEqualByComparingTo(new BigDecimal("49.99"));
        server.verify();
    }

    @Test
    void getProductThrowsResourceNotFoundOn404AndNullBody() {
        server.expect(requestTo("http://product-service/api/products/99"))
                .andRespond(withResourceNotFound());

        assertThatThrownBy(() -> client.getProduct(99L))
                .isInstanceOf(ResourceNotFoundException.class);

        server.reset();
        server.expect(requestTo("http://product-service/api/products/100"))
                .andRespond(withSuccess("", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.getProduct(100L))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
