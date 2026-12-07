package com.shopnexus.payment.internal;

import java.math.BigDecimal;
import java.time.Instant;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.shopnexus.shared.web.PageResponse;

@Component
@Transactional(readOnly = true)
public class PaymentAdmin {

    private final PaymentRepository payments;

    PaymentAdmin(PaymentRepository payments) {
        this.payments = payments;
    }

    public record AdminPaymentView(String paymentId, String orderNumber, Long userId, String method, String status,
            BigDecimal amount, String currency, String gatewayRef, String failureReason, String customerEmail,
            Instant createdAt, Instant updatedAt) {
    }

    public PageResponse<AdminPaymentView> list(String status, int page, int size) {
        var pageable = PageRequest.of(page, Math.min(size, 100), Sort.by(Sort.Direction.DESC, "createdAt"));
        var result = status == null || status.isBlank() ? payments.findAll(pageable)
                : payments.findByStatus(Payment.Status.valueOf(status.toUpperCase()), pageable);
        return PageResponse.of(result, p -> new AdminPaymentView(p.getPublicId().toString(), p.getOrderNumber(),
                p.getUserId(), p.getMethod().name(), p.getStatus().name(), p.getAmount(), p.getCurrency(),
                p.getGatewayRef(), p.getFailureReason(), p.getCustomerEmail(), p.getCreatedAt(), p.getUpdatedAt()));
    }
}
