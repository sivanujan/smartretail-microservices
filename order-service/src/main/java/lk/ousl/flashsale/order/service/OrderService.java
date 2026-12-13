package lk.ousl.flashsale.order.service;

import java.util.List;
import lk.ousl.flashsale.order.dto.OrderRequest;
import lk.ousl.flashsale.order.dto.OrderResponse;

public interface OrderService {

    OrderResponse placeOrder(OrderRequest request);

    List<OrderResponse> getAll();

    OrderResponse getById(Long id);
}
