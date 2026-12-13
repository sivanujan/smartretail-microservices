package lk.ousl.flashsale.payment.service.impl;

import java.util.Optional;
import lk.ousl.flashsale.payment.dto.PaymentRequest;
import lk.ousl.flashsale.payment.dto.PaymentResponse;
import lk.ousl.flashsale.payment.exception.PaymentFailedException;
import lk.ousl.flashsale.payment.exception.ResourceNotFoundException;
import lk.ousl.flashsale.payment.model.Payment;
import lk.ousl.flashsale.payment.repository.PaymentRepository;
import lk.ousl.flashsale.payment.service.PaymentService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PaymentServiceImpl implements PaymentService {

    private final PaymentRepository repository;

    public PaymentServiceImpl(PaymentRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional
    public PaymentResponse process(PaymentRequest request) {
        Optional<Payment> existingOpt = repository.findByOrderId(request.orderId());
        if (existingOpt.isPresent()) {
            Payment existing = existingOpt.get();
            if ("SUCCESS".equalsIgnoreCase(existing.getStatus())) {
                return toResponse(existing);
            }
        }

        Payment payment = existingOpt.orElseGet(Payment::new);
        payment.setOrderId(request.orderId());
        payment.setAmount(request.amount());
        payment.setMethod(request.method());

        if ("FAIL".equalsIgnoreCase(request.method()) || "DECLINED".equalsIgnoreCase(request.method())) {
            payment.setStatus("FAILED");
            repository.save(payment);
            throw new PaymentFailedException("Payment declined for orderId: " + request.orderId());
        }

        payment.setStatus("SUCCESS");
        return toResponse(repository.save(payment));
    }

    @Override
    public PaymentResponse getById(Long id) {
        Payment payment = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found with id: " + id));
        return toResponse(payment);
    }

    @Override
    public PaymentResponse getByOrderId(Long orderId) {
        Payment payment = repository.findByOrderId(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found for orderId: " + orderId));
        return toResponse(payment);
    }

    private PaymentResponse toResponse(Payment payment) {
        return new PaymentResponse(
                payment.getId(),
                payment.getOrderId(),
                payment.getAmount(),
                payment.getMethod(),
                payment.getStatus(),
                payment.getCreatedAt()
        );
    }
}
