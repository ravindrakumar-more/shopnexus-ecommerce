package com.shopnexus.notification.gateway;

import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.HttpClientSettings;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

/** Brevo "send transactional email" API: {@code POST /v3/smtp/email}. */
class BrevoEmailGateway implements EmailGateway {

    private final RestClient http;
    private final BrevoProperties props;

    BrevoEmailGateway(RestClient.Builder builder, BrevoProperties props) {
        this.props = props;
        var settings = HttpClientSettings.defaults().withTimeouts(props.timeout(), props.timeout());
        this.http = builder.baseUrl(props.baseUrl())
                .requestFactory(ClientHttpRequestFactoryBuilder.detect().build(settings))
                .defaultHeader("api-key", props.apiKey())
                .defaultHeader("accept", MediaType.APPLICATION_JSON_VALUE)
                .build();
    }

    record BrevoResponse(String messageId) {
    }

    @Override
    public String send(EmailMessage m) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("sender", Map.of("name", props.senderName(), "email", props.senderEmail()));
        body.put("to", List.of(m.toName() == null ? Map.of("email", m.toEmail())
                : Map.of("email", m.toEmail(), "name", m.toName())));
        body.put("subject", m.subject());
        body.put("htmlContent", m.html());
        if (m.attachments() != null && !m.attachments().isEmpty()) {
            List<Map<String, String>> attachments = new ArrayList<>();
            m.attachments().forEach(a -> attachments.add(Map.of("name", a.fileName(),
                    "content", Base64.getEncoder().encodeToString(a.content()))));
            body.put("attachment", attachments);
        }
        var res = http.post().uri("/smtp/email").contentType(MediaType.APPLICATION_JSON).body(body).retrieve()
                .onStatus(HttpStatusCode::isError, (rq, rs) -> {
                    throw new IllegalStateException("Brevo rejected the e-mail: HTTP " + rs.getStatusCode()
                            + " " + new String(rs.getBody().readAllBytes()));
                })
                .body(BrevoResponse.class);
        return res == null ? null : res.messageId();
    }

    @Override
    public String provider() {
        return "BREVO";
    }
}
