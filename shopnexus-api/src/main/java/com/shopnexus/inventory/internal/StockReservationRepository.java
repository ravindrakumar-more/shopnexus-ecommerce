package com.shopnexus.inventory.internal;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

interface StockReservationRepository extends JpaRepository<StockReservation, Long> {

    List<StockReservation> findByOrderIdAndStatus(Long orderId, StockReservation.Status status);
}
