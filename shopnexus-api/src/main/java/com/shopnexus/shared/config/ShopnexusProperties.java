package com.shopnexus.shared.config;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Cross-cutting application settings (module-specific settings live in each module). */
@ConfigurationProperties("shopnexus")
public record ShopnexusProperties(Cors cors, String publicBaseUrl) {

    public ShopnexusProperties {
        cors = cors == null ? new Cors(List.of("http://localhost:5173")) : cors;
        publicBaseUrl = publicBaseUrl == null ? "http://localhost:5173" : publicBaseUrl;
    }

    public record Cors(List<String> allowedOrigins) {
    }
}
