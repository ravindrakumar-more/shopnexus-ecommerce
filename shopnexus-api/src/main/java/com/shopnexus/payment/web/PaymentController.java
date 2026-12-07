package com.shopnexus.payment.web;

import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.shopnexus.payment.gateway.WebhookSignatureVerifier;
import com.shopnexus.payment.internal.PaymentService;
import com.shopnexus.payment.internal.PaymentService.PaymentStatusView;
import com.shopnexus.shared.security.AuthenticatedUser;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import tools.jackson.databind.json.JsonMapper;

@RestController
@RequestMapping("/api/payments")
@Tag(name = "Payments")
class PaymentController {

    private static final Logger log = LoggerFactory.getLogger(PaymentController.class);

    private final PaymentService payments;
    private final WebhookSignatureVerifier verifier;
    private final JsonMapper json;

    PaymentController(PaymentService payments, WebhookSignatureVerifier verifier, JsonMapper json) {
        this.payments = payments;
        this.verifier = verifier;
        this.json = json;
    }

    record ConfirmRequest(Boolean simulateApproval) {
    }

    @PostMapping("/{paymentId}/confirm")
    @Operation(summary = "Shopper finished the PayNexus flow — re-check the status with the gateway")
    PaymentStatusView confirm(@PathVariable UUID paymentId, @AuthenticationPrincipal AuthenticatedUser user,
            @RequestBody(required = false) ConfirmRequest body) {
        return payments.confirm(paymentId, user.id(), body == null ? null : body.simulateApproval());
    }

    @PostMapping("/paynexus/callback")
    @Operation(summary = "Shopper returned from the PayNexus hosted checkout (signed redirect parameters)")
    PaymentStatusView callback(@AuthenticationPrincipal AuthenticatedUser user,
            @org.springframework.web.bind.annotation.RequestBody PaymentService.CallbackParams params) {
        return payments.handleCallback(params, user.id());
    }

    @GetMapping("/{paymentId}")
    PaymentStatusView status(@PathVariable UUID paymentId, @AuthenticationPrincipal AuthenticatedUser user) {
        return payments.status(paymentId, user.id());
    }

    @PostMapping("/webhooks/paynexus")
    @Operation(summary = "PayNexus webhook (HMAC-SHA256 signed)")
    ResponseEntity<Void> webhook(@RequestHeader(name = "X-PayNexus-Signature", required = false) String signature,
            @RequestBody String payload) {
        if (!verifier.verify(signature, payload)) {
            log.warn("Rejected PayNexus webhook with invalid signature");
            return ResponseEntity.status(401).build();
        }
        var node = json.readTree(payload);
        var sessionId = node.path("data").path("sessionId").asString(null);
        if (sessionId == null || sessionId.isBlank()) return ResponseEntity.badRequest().build();
        log.info("PayNexus webhook {} for session {}", node.path("event").asString(""), sessionId);
        payments.onGatewayUpdate(sessionId);
        return ResponseEntity.ok().build();
    }
}
