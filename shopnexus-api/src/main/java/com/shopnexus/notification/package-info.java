/**
 * Notifications: transactional e-mails (Thymeleaf templates under {@code templates/email}) delivered through the
 * Brevo API, with an idempotent delivery log in the {@code notification} schema. Purely event-driven.
 */
@ApplicationModule(displayName = "Notification")
package com.shopnexus.notification;

import org.springframework.modulith.ApplicationModule;
