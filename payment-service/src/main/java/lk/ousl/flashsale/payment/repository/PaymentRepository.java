package lk.ousl.flashsale.payment.repository;

import java.util.Optional;
import lk.ousl.flashsale.payment.model.Payment;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentRepository extends JpaRepository<Payment, Long> {
    Optional<Payment> findByOrderId(Long orderId);
}
