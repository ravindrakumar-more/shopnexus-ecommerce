package com.shopnexus.payment.gateway;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * In-process PayNexus sandbox for local development, tests and demos. A session stays PENDING until the client
 * "completes" it through {@link #complete(String, boolean)} (exposed only in simulator mode).
 */
@Component
@ConditionalOnProperty(name = "shopnexus.payment.paynexus.mode", havingValue = "simulator", matchIfMissing = true)
public class PayNexusSimulatorGateway implements PayNexusGateway {

    private static final Logger log = LoggerFactory.getLogger(PayNexusSimulatorGateway.class);

    private record SimSession(Session session, BigDecimal amount) {
    }

    private final Map<String, SimSession> sessions = new ConcurrentHashMap<>();

    @Override
    public Session createSession(CreateSession req) {
        var id = "cks_sim_" + random();
        var session = new Session(id, Status.PENDING, null, null, null, null);
        sessions.put(id, new SimSession(session, req.amount()));
        log.info("[PayNexus simulator] session {} for {} {} ({})", id, req.amount(), req.currency(), req.orderId());
        return session;
    }

    @Override
    public Session retrieveSession(String sessionId) {
        var s = sessions.get(sessionId);
        // in-memory only: sessions created before a restart are reported as expired
        return s != null ? s.session() : new Session(sessionId, Status.EXPIRED, null, null, null, "Unknown session");
    }

    @Override
    public void refund(String paymentId, BigDecimal amount, String reason) {
        log.info("[PayNexus simulator] refunded {} on {} ({})", amount, paymentId, reason);
    }

    @Override
    public boolean isSimulator() {
        return true;
    }

    /** Simulates the shopper approving / declining on the hosted checkout. */
    public void complete(String sessionId, boolean approve) {
        sessions.computeIfPresent(sessionId, (id, s) -> new SimSession(approve
                ? new Session(id, Status.SUCCEEDED, null, "pay_sim_" + random(), s.amount(), null)
                : new Session(id, Status.FAILED, null, null, null, "Payment declined by issuing bank (simulated)"),
                s.amount()));
    }

    private static String random() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 16);
    }
}
