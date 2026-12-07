package lk.ousl.luxeretail.order;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class OrderService {

    private final OrderRepository repository;
    private final InventoryClient inventoryClient;

    public OrderService(OrderRepository repository, InventoryClient inventoryClient) {
        this.repository = repository;
        this.inventoryClient = inventoryClient;
    }

    public CustomerOrder place(OrderRequest request) {
        CustomerOrder order = new CustomerOrder();
        order.setProductId(request.productId());
        order.setQuantity(request.quantity());
        order.setCustomerEmail(request.customerEmail());

        boolean reserved = inventoryClient.reserve(request.productId(), request.quantity());
        order.setStatus(reserved ? CustomerOrder.Status.CONFIRMED : CustomerOrder.Status.REJECTED);
        return repository.save(order);
    }

    public CustomerOrder get(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
    }
}
