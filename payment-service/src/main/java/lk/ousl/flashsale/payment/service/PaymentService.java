package lk.ousl.flashsale.payment.service;

import lk.ousl.flashsale.payment.dto.PaymentRequest;
import lk.ousl.flashsale.payment.dto.PaymentResponse;

public interface PaymentService {

    PaymentResponse process(PaymentRequest request);

    PaymentResponse getById(Long id);

    PaymentResponse getByOrderId(Long orderId);
}
