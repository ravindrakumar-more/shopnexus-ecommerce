package com.shopnexus.notification.internal;

import java.time.Instant;

import org.hibernate.annotations.CreationTimestamp;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "notifications", schema = "notification")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Notification {

    public enum Status { PENDING, SENT, FAILED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 20)
    private String channel = "EMAIL";

    @Column(nullable = false, length = 40)
    private String template;

    @Column(name = "recipient_email", nullable = false, length = 320)
    private String recipientEmail;

    @Column(name = "recipient_name", length = 150)
    private String recipientName;

    @Column(nullable = false)
    private String subject;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status;

    @Column(nullable = false, length = 20)
    private String provider;

    @Column(name = "provider_message_id")
    private String providerMessageId;

    @Column(length = 1000)
    private String error;

    @Column(name = "reference_type", length = 40)
    private String referenceType;

    @Column(name = "reference_id", length = 64)
    private String referenceId;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "sent_at")
    private Instant sentAt;

    Notification(String template, String recipientEmail, String recipientName, String subject, String provider,
            String referenceType, String referenceId) {
        this.template = template;
        this.recipientEmail = recipientEmail;
        this.recipientName = recipientName;
        this.subject = subject;
        this.provider = provider;
        this.referenceType = referenceType;
        this.referenceId = referenceId;
        this.status = Status.PENDING;
    }

    void sent(String messageId) {
        status = Status.SENT;
        providerMessageId = messageId;
        sentAt = Instant.now();
        error = null;
    }

    void failed(String error) {
        status = Status.FAILED;
        this.error = error == null ? "unknown" : error.length() > 1000 ? error.substring(0, 1000) : error;
    }
}
