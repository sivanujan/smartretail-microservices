package lk.ousl.flashsale.inventory.repository;

import java.util.List;
import java.util.Optional;
import lk.ousl.flashsale.inventory.model.StockReservation;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StockReservationRepository extends JpaRepository<StockReservation, Long> {

    Optional<StockReservation> findByOrderIdAndProductId(Long orderId, Long productId);

    List<StockReservation> findByOrderId(Long orderId);
}
