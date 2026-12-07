package com.shopnexus.payment.internal;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

interface PaymentRepository extends JpaRepository<Payment, Long> {

    Optional<Payment> findByPublicId(UUID publicId);

    Optional<Payment> findByOrderId(Long orderId);

    Optional<Payment> findByGatewayRef(String gatewayRef);

    Page<Payment> findByStatus(Payment.Status status, Pageable pageable);
}
