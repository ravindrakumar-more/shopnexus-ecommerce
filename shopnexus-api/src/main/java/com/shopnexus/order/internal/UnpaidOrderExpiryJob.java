package com.shopnexus.order.internal;

import java.time.Instant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Releases stock held by orders whose online payment never completed. Single-instance deployment; with several
 * replicas guard this with a distributed lock (e.g. ShedLock on the same PostgreSQL database).
 */
@Component
class UnpaidOrderExpiryJob {

    private static final Logger log = LoggerFactory.getLogger(UnpaidOrderExpiryJob.class);

    private final OrderRepository orders;
    private final OrderService service;
    private final CommerceProperties props;

    UnpaidOrderExpiryJob(OrderRepository orders, OrderService service, CommerceProperties props) {
        this.orders = orders;
        this.service = service;
        this.props = props;
    }

    @Scheduled(fixedDelayString = "${shopnexus.commerce.expiry-check-interval:PT5M}", initialDelayString = "PT1M")
    void expireUnpaidOrders() {
        var ids = orders.findUnpaidBefore(Instant.now().minus(props.paymentWindow()));
        for (Long id : ids) {
            try {
                service.expire(id);
            } catch (RuntimeException e) {
                log.warn("Could not expire order {}: {}", id, e.getMessage());
            }
        }
        if (!ids.isEmpty()) log.info("Expired {} unpaid orders", ids.size());
    }
}
