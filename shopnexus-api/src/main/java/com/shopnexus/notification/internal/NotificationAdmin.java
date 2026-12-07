package com.shopnexus.notification.internal;

import java.time.Instant;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.shopnexus.notification.NotificationApi;
import com.shopnexus.shared.web.PageResponse;

@Component
@Transactional(readOnly = true)
public class NotificationAdmin implements NotificationApi {

    private final NotificationRepository repo;

    NotificationAdmin(NotificationRepository repo) {
        this.repo = repo;
    }

    public record NotificationView(Long id, String template, String recipientEmail, String subject, String status,
            String provider, String providerMessageId, String error, String referenceType, String referenceId,
            Instant createdAt, Instant sentAt) {
    }

    public PageResponse<NotificationView> list(String status, int page, int size) {
        var pageable = PageRequest.of(page, Math.min(size, 100));
        var result = status == null || status.isBlank() ? repo.findAllByOrderByCreatedAtDesc(pageable)
                : repo.findByStatusOrderByCreatedAtDesc(Notification.Status.valueOf(status.toUpperCase()), pageable);
        return PageResponse.of(result, n -> new NotificationView(n.getId(), n.getTemplate(), n.getRecipientEmail(),
                n.getSubject(), n.getStatus().name(), n.getProvider(), n.getProviderMessageId(), n.getError(),
                n.getReferenceType(), n.getReferenceId(), n.getCreatedAt(), n.getSentAt()));
    }

    @Override
    public long countFailed() {
        return repo.countByStatus(Notification.Status.FAILED);
    }
}
