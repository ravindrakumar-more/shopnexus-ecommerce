package com.shopnexus.identity.internal;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param claimNamespace namespace of the custom claims an Auth0 Action adds to access tokens
 *                       (e.g. {@code https://shopnexus.app/roles}, {@code .../email}, {@code .../name})
 * @param adminEmails    users with these e-mails are promoted to ADMIN on sign-in (bootstrap for demos)
 * @param devJwtSecret   HMAC secret used only by the {@code local-auth} profile
 */
@ConfigurationProperties("shopnexus.identity")
public record IdentityProperties(String claimNamespace, List<String> adminEmails, String devJwtSecret) {

    public IdentityProperties {
        claimNamespace = claimNamespace == null ? "https://shopnexus.app/" : claimNamespace;
        adminEmails = adminEmails == null ? List.of() : adminEmails.stream().map(String::toLowerCase).toList();
    }

    public String claim(String name) {
        return claimNamespace + name;
    }
}
