package com.shopnexus.notification.internal;

import java.util.Optional;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Writes the delivery log in its own transactions so attempts are recorded even when the surrounding event
 * listener fails and is retried by the Modulith outbox.
 */
@Component
class DeliveryLog {

    private final NotificationRepository repo;

    DeliveryLog(NotificationRepository repo) {
        this.repo = repo;
    }

    /** @return the log row to use, or empty if this exact mail was already sent (idempotency). */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Optional<Long> begin(EmailTemplate template, String email, String name, String subject, String provider,
            String refType, String refId) {
        var existing = repo.findByTemplateAndReferenceTypeAndReferenceIdAndRecipientEmail(template.name(), refType,
                refId, email);
        if (existing.isPresent()) {
            return existing.get().getStatus() == Notification.Status.SENT ? Optional.empty()
                    : Optional.of(existing.get().getId());
        }
        return Optional.of(repo.save(new Notification(template.name(), email, name, subject, provider, refType, refId)).getId());
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void sent(Long id, String messageId) {
        repo.findById(id).ifPresent(n -> n.sent(messageId));
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void failed(Long id, String error) {
        repo.findById(id).ifPresent(n -> n.failed(error));
    }
}
