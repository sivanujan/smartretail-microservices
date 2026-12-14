package lk.ousl.flashsale.customer.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import lk.ousl.flashsale.customer.dto.CustomerRequest;
import lk.ousl.flashsale.customer.dto.CustomerResponse;
import lk.ousl.flashsale.customer.exception.DuplicateEmailException;
import lk.ousl.flashsale.customer.exception.ResourceNotFoundException;
import lk.ousl.flashsale.customer.model.Customer;
import lk.ousl.flashsale.customer.repository.CustomerRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CustomerServiceImplTest {

    @Mock
    private CustomerRepository repository;

    @InjectMocks
    private CustomerServiceImpl service;

    private Customer sampleCustomer() {
        Customer c = new Customer();
        c.setId(1L);
        c.setName("Nimali");
        c.setEmail("nimali@example.com");
        c.setPhone("0771234567");
        c.setAddress("Colombo");
        return c;
    }

    @Test
    void getAllUpdateAndDeleteCustomer() {
        Customer customer = sampleCustomer();
        when(repository.findAll()).thenReturn(List.of(customer));
        when(repository.findById(1L)).thenReturn(Optional.of(customer));
        when(repository.save(any(Customer.class))).thenReturn(customer);

        List<CustomerResponse> all = service.getAll();
        assertThat(all).hasSize(1);

        CustomerRequest sameEmail = new CustomerRequest("Nimali P", "nimali@example.com", "0770000000", "Kandy");
        CustomerResponse updated = service.update(1L, sameEmail);
        assertThat(updated.name()).isEqualTo("Nimali P");

        service.delete(1L);
        verify(repository).delete(customer);
    }

    @Test
    void updateWithNewDuplicateEmailThrowsConflict() {
        Customer customer = sampleCustomer();
        when(repository.findById(1L)).thenReturn(Optional.of(customer));
        when(repository.existsByEmail("other@example.com")).thenReturn(true);

        CustomerRequest req = new CustomerRequest("Nimali", "other@example.com", "0771234567", "Colombo");
        assertThatThrownBy(() -> service.update(1L, req))
                .isInstanceOf(DuplicateEmailException.class);
    }

    @Test
    void deleteMissingCustomerThrowsNotFound() {
        when(repository.findById(99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.delete(99L))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
