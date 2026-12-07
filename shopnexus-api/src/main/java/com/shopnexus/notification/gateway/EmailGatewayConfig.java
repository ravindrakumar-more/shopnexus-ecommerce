package com.shopnexus.notification.gateway;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

/** Uses Brevo when an API key + sender are configured; otherwise logs e-mails (local development). */
@Configuration(proxyBeanMethods = false)
class EmailGatewayConfig {

    private static final Logger log = LoggerFactory.getLogger(EmailGatewayConfig.class);

    @Bean
    EmailGateway emailGateway(BrevoProperties props, RestClient.Builder builder) {
        if (props.configured()) {
            log.info("E-mail delivery via Brevo as {}", props.senderEmail());
            return new BrevoEmailGateway(builder, props);
        }
        log.warn("BREVO_API_KEY / BREVO_SENDER_EMAIL not set — e-mails will only be logged");
        return new LoggingEmailGateway();
    }
}
