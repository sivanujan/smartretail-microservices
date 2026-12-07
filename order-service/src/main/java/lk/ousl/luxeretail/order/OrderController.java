package lk.ousl.luxeretail.order;

import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;
    private final OrderRepository repository;

    public OrderController(OrderService orderService, OrderRepository repository) {
        this.orderService = orderService;
        this.repository = repository;
    }

    @PostMapping
    public ResponseEntity<CustomerOrder> place(@Valid @RequestBody OrderRequest request) {
        CustomerOrder order = orderService.place(request);
        HttpStatus status = order.getStatus() == CustomerOrder.Status.CONFIRMED
                ? HttpStatus.CREATED : HttpStatus.CONFLICT;
        return ResponseEntity.status(status).body(order);
    }

    @GetMapping("/{id}")
    public CustomerOrder get(@PathVariable Long id) {
        return orderService.get(id);
    }

    @GetMapping
    public List<CustomerOrder> list() {
        return repository.findAll();
    }
}
