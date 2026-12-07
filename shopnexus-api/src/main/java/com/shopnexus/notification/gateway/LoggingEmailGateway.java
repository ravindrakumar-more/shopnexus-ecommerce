package com.shopnexus.notification.gateway;

import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

class LoggingEmailGateway implements EmailGateway {

    private static final Logger log = LoggerFactory.getLogger(LoggingEmailGateway.class);

    @Override
    public String send(EmailMessage m) {
        log.info("[email:log] to={} subject=\"{}\" attachments={} htmlLength={}", m.toEmail(), m.subject(),
                m.attachments() == null ? 0 : m.attachments().size(), m.html().length());
        return "log-" + UUID.randomUUID();
    }

    @Override
    public String provider() {
        return "LOG";
    }
}
