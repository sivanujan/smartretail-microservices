package lk.ousl.flashsale.order.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.math.BigDecimal;
import java.util.List;
import lk.ousl.flashsale.order.dto.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class RemoteServiceClientTest {

    private MockRestServiceServer server;
    private RemoteServiceClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new RemoteServiceClient(builder);
    }

    @Test
    void allRemoteCallsDeserializeResponses() {
        server.expect(requestTo("http://customer-service/api/customers/1"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("{\"id\":1,\"name\":\"Nimali\",\"email\":\"n@example.com\"}", MediaType.APPLICATION_JSON));
        CustomerDto customer = client.getCustomer(1L);
        assertThat(customer.email()).isEqualTo("n@example.com");

        server.reset();
        server.expect(requestTo("http://product-service/api/products/10"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("{\"id\":10,\"name\":\"Saree\",\"price\":50.00}", MediaType.APPLICATION_JSON));
        ProductDto product = client.getProduct(10L);
        assertThat(product.price()).isEqualByComparingTo("50.00");

        server.reset();
        server.expect(requestTo("http://inventory-service/api/inventory/reserve"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("{\"orderId\":1,\"productId\":10,\"quantity\":2,\"status\":\"RESERVED\",\"availableQuantity\":8}", MediaType.APPLICATION_JSON));
        StockReservationDto reserved = client.reserveInventory(1L, 10L, 2);
        assertThat(reserved.status()).isEqualTo("RESERVED");

        server.reset();
        server.expect(requestTo("http://inventory-service/api/inventory/release"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("[{\"orderId\":1,\"productId\":10,\"quantity\":2,\"status\":\"RELEASED\",\"availableQuantity\":10}]", MediaType.APPLICATION_JSON));
        List<StockReservationDto> released = client.releaseInventory(1L, 10L);
        assertThat(released).hasSize(1);

        server.reset();
        server.expect(requestTo("http://payment-service/api/payments"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("{\"id\":5,\"orderId\":1,\"amount\":100.00,\"status\":\"SUCCESS\"}", MediaType.APPLICATION_JSON));
        PaymentDto payment = client.createPayment(new PaymentRequest(1L, new BigDecimal("100.00"), "CARD"));
        assertThat(payment.status()).isEqualTo("SUCCESS");
    }
}
