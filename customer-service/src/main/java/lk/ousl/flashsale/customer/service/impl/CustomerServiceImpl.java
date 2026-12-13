package lk.ousl.flashsale.customer.service.impl;

import java.util.List;
import lk.ousl.flashsale.customer.dto.CustomerRequest;
import lk.ousl.flashsale.customer.dto.CustomerResponse;
import lk.ousl.flashsale.customer.exception.DuplicateEmailException;
import lk.ousl.flashsale.customer.exception.ResourceNotFoundException;
import lk.ousl.flashsale.customer.model.Customer;
import lk.ousl.flashsale.customer.repository.CustomerRepository;
import lk.ousl.flashsale.customer.service.CustomerService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CustomerServiceImpl implements CustomerService {

    private final CustomerRepository repository;

    public CustomerServiceImpl(CustomerRepository repository) {
        this.repository = repository;
    }

    @Override
    public List<CustomerResponse> getAll() {
        return repository.findAll().stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    public CustomerResponse getById(Long id) {
        return toResponse(findCustomer(id));
    }

    @Override
    @Transactional
    public CustomerResponse create(CustomerRequest request) {
        if (repository.existsByEmail(request.email())) {
            throw new DuplicateEmailException("Email already registered: " + request.email());
        }
        Customer customer = new Customer();
        applyRequest(customer, request);
        return toResponse(repository.save(customer));
    }

    @Override
    @Transactional
    public CustomerResponse update(Long id, CustomerRequest request) {
        Customer customer = findCustomer(id);
        if (!customer.getEmail().equalsIgnoreCase(request.email())
                && repository.existsByEmail(request.email())) {
            throw new DuplicateEmailException("Email already registered: " + request.email());
        }
        applyRequest(customer, request);
        return toResponse(repository.save(customer));
    }

    @Override
    @Transactional
    public void delete(Long id) {
        Customer customer = findCustomer(id);
        repository.delete(customer);
    }

    private Customer findCustomer(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found with id: " + id));
    }

    private void applyRequest(Customer customer, CustomerRequest request) {
        customer.setName(request.name());
        customer.setEmail(request.email());
        customer.setPhone(request.phone());
        customer.setAddress(request.address());
    }

    private CustomerResponse toResponse(Customer customer) {
        return new CustomerResponse(
                customer.getId(),
                customer.getName(),
                customer.getEmail(),
                customer.getPhone(),
                customer.getAddress()
        );
    }
}
