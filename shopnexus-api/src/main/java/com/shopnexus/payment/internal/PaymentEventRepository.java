package com.shopnexus.payment.internal;

import org.springframework.data.jpa.repository.JpaRepository;

interface PaymentEventRepository extends JpaRepository<PaymentEvent, Long> {
}
