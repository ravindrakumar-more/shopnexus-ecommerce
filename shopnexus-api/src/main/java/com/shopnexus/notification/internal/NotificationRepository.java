package com.shopnexus.notification.internal;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

interface NotificationRepository extends JpaRepository<Notification, Long> {

    Optional<Notification> findByTemplateAndReferenceTypeAndReferenceIdAndRecipientEmail(String template,
            String referenceType, String referenceId, String recipientEmail);

    Page<Notification> findAllByOrderByCreatedAtDesc(Pageable pageable);

    Page<Notification> findByStatusOrderByCreatedAtDesc(Notification.Status status, Pageable pageable);

    long countByStatus(Notification.Status status);
}
