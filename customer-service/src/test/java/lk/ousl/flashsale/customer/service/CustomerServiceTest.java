package lk.ousl.flashsale.customer.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import lk.ousl.flashsale.customer.dto.CustomerRequest;
import lk.ousl.flashsale.customer.dto.CustomerResponse;
import lk.ousl.flashsale.customer.exception.DuplicateEmailException;
import lk.ousl.flashsale.customer.exception.ResourceNotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class CustomerServiceTest {

    @Autowired
    private CustomerService service;

    @Test
    void createAndRetrieveCustomer() {
        CustomerResponse created = service.create(new CustomerRequest(
                "Nimali Perera",
                "nimali@example.com",
                "+94771234567",
                "Colombo 07"
        ));
        assertThat(created.id()).isNotNull();
        assertThat(service.getById(created.id()).email()).isEqualTo("nimali@example.com");
    }

    @Test
    void createDuplicateEmailThrowsConflict() {
        service.create(new CustomerRequest("Kamal", "kamal@example.com", "0771112222", "Kandy"));
        assertThatThrownBy(() -> service.create(
                new CustomerRequest("Kamal 2", "kamal@example.com", "0773334444", "Galle")))
                .isInstanceOf(DuplicateEmailException.class);
    }

    @Test
    void getMissingCustomerThrowsNotFound() {
        assertThatThrownBy(() -> service.getById(99999L))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
