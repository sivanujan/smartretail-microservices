package lk.ousl.flashsale.order.controller;

import jakarta.validation.Valid;
import java.util.List;
import lk.ousl.flashsale.order.dto.OrderRequest;
import lk.ousl.flashsale.order.dto.OrderResponse;
import lk.ousl.flashsale.order.model.Order;
import lk.ousl.flashsale.order.service.OrderService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService service;

    public OrderController(OrderService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<OrderResponse> place(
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
        OrderResponse response = service.placeOrder(normalized);
        HttpStatus status = switch (response.status()) {
            case CONFIRMED -> HttpStatus.CREATED;
            case PENDING -> HttpStatus.ACCEPTED;
            case REJECTED -> HttpStatus.CONFLICT;
        };
        return ResponseEntity.status(status).body(response);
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
