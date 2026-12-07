package com.shopnexus.payment.web;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.shopnexus.payment.internal.PaymentAdmin;
import com.shopnexus.payment.internal.PaymentAdmin.AdminPaymentView;
import com.shopnexus.shared.web.PageResponse;

import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/admin/payments")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin · Payments")
class AdminPaymentController {

    private final PaymentAdmin payments;

    AdminPaymentController(PaymentAdmin payments) {
        this.payments = payments;
    }

    @GetMapping
    PageResponse<AdminPaymentView> list(@RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return payments.list(status, page, size);
    }
}
