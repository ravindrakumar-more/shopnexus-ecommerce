package com.shopnexus.notification.gateway;

import java.util.List;

/** Port for e-mail delivery. Adapters: Brevo (real) and logging (no credentials configured). */
public interface EmailGateway {

    /** @return provider message id */
    String send(EmailMessage message);

    String provider();

    record EmailMessage(String toEmail, String toName, String subject, String html, List<Attachment> attachments) {
    }

    record Attachment(String fileName, byte[] content) {
    }
}
