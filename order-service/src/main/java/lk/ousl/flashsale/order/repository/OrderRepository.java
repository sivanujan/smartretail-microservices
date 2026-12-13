package lk.ousl.flashsale.order.repository;

import java.util.Optional;
import lk.ousl.flashsale.order.model.Order;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderRepository extends JpaRepository<Order, Long> {

    Optional<Order> findByIdempotencyKey(String idempotencyKey);
}
