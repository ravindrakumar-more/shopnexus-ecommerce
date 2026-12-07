package com.shopnexus.notification.internal;

import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

import com.shopnexus.notification.gateway.EmailGateway;
import com.shopnexus.notification.gateway.EmailGateway.Attachment;
import com.shopnexus.notification.gateway.EmailGateway.EmailMessage;
import com.shopnexus.shared.config.ShopnexusProperties;

/** Renders a template and delivers it, recording every attempt. Failures propagate so the outbox retries. */
@Service
class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    private final TemplateEngine templates;
    private final EmailGateway gateway;
    private final DeliveryLog deliveryLog;
    private final ShopnexusProperties app;

    EmailService(TemplateEngine templates, EmailGateway gateway, DeliveryLog deliveryLog, ShopnexusProperties app) {
        this.templates = templates;
        this.gateway = gateway;
        this.deliveryLog = deliveryLog;
        this.app = app;
    }

    void send(EmailTemplate template, String toEmail, String toName, String subject, Map<String, Object> model,
            String refType, String refId, List<Attachment> attachments) {
        if (toEmail == null || toEmail.isBlank()) {
            log.warn("Skipping {} e-mail for {} {}: recipient has no e-mail address", template, refType, refId);
            return;
        }
        var logId = deliveryLog.begin(template, toEmail, toName, subject, gateway.provider(), refType, refId);
        if (logId.isEmpty()) {
            log.debug("{} e-mail for {} {} already sent", template, refType, refId);
            return;
        }
        var ctx = new Context(Locale.ENGLISH);
        ctx.setVariables(model);
        ctx.setVariable("appUrl", app.publicBaseUrl());
        ctx.setVariable("name", toName == null ? "there" : toName.split(" ")[0]);
        try {
            var html = templates.process("email/" + template.view, ctx);
            var messageId = gateway.send(new EmailMessage(toEmail, toName, subject, html, attachments));
            deliveryLog.sent(logId.get(), messageId);
        } catch (RuntimeException e) {
            deliveryLog.failed(logId.get(), e.getMessage());
            throw e;
        }
    }
}
