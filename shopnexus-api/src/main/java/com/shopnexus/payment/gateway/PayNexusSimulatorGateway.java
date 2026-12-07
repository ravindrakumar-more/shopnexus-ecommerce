package com.shopnexus.payment.gateway;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * In-process PayNexus sandbox for local development and demos. An intent stays REQUIRES_ACTION until the
 * client "completes" it through {@link #complete(String, boolean)} (exposed only in simulator mode).
 */
@Component
@ConditionalOnProperty(name = "shopnexus.payment.paynexus.mode", havingValue = "simulator", matchIfMissing = true)
public class PayNexusSimulatorGateway implements PayNexusGateway {

    private static final Logger log = LoggerFactory.getLogger(PayNexusSimulatorGateway.class);

    private final Map<String, Intent> intents = new ConcurrentHashMap<>();

    @Override
    public Intent createIntent(CreateIntent req) {
        var id = "pnx_sim_" + UUID.randomUUID().toString().replace("-", "").substring(0, 20);
        var intent = new Intent(id, Status.REQUIRES_ACTION, id + "_secret", null, null);
        intents.put(id, intent);
        log.info("[PayNexus simulator] intent {} for {} {} ({})", id, req.amountMinor(), req.currency(), req.reference());
        return intent;
    }

    @Override
    public Intent retrieveIntent(String intentId) {
        var intent = intents.get(intentId);
        // the simulator is in-memory: intents created before a restart are reported as failed
        return intent != null ? intent : new Intent(intentId, Status.FAILED, null, null, "Unknown intent");
    }

    @Override
    public void refund(String intentId, long amountMinor, String reason) {
        log.info("[PayNexus simulator] refunded {} on {} ({})", amountMinor, intentId, reason);
    }

    @Override
    public boolean isSimulator() {
        return true;
    }

    /** Simulates the shopper approving / declining the payment on the PayNexus sheet. */
    public void complete(String intentId, boolean approve) {
        intents.computeIfPresent(intentId, (id, i) -> new Intent(id, approve ? Status.SUCCEEDED : Status.FAILED,
                i.clientSecret(), null, approve ? null : "Payment declined by the bank (simulated)"));
    }
}
