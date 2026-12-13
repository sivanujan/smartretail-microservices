package lk.ousl.flashsale.order.controller;

import jakarta.validation.Valid;
import java.util.List;
import lk.ousl.flashsale.order.dto.OrderRequest;
import lk.ousl.flashsale.order.dto.OrderResponse;
import lk.ousl.flashsale.order.service.OrderService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService service;

    public OrderController(OrderService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrderResponse place(
            @Valid @RequestBody OrderRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKeyHeader
    ) {
        String effectiveKey = (idempotencyKeyHeader != null && !idempotencyKeyHeader.isBlank())
                ? idempotencyKeyHeader.trim()
                : request.idempotencyKey();
        OrderRequest normalized = new OrderRequest(
                request.customerId(),
                request.productId(),
                request.quantity(),
                request.paymentMethod(),
                effectiveKey
        );
        return service.placeOrder(normalized);
    }

    @GetMapping
    public List<OrderResponse> list() {
        return service.getAll();
    }

    @GetMapping("/{id}")
    public OrderResponse get(@PathVariable Long id) {
        return service.getById(id);
    }
}
