package com.shopnexus.identity.internal;

import java.time.Duration;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.shopnexus.shared.cache.CacheSpec;
import com.shopnexus.shared.security.AuthenticatedUser;

import tools.jackson.core.type.TypeReference;

@Configuration(proxyBeanMethods = false)
class IdentityCaches {

    /** subject → principal; avoids a DB round-trip on every authenticated request. */
    static final String PRINCIPAL = "identity.principal";

    @Bean
    CacheSpec principalCache() {
        return CacheSpec.of(PRINCIPAL, Duration.ofMinutes(15), new TypeReference<AuthenticatedUser>() { });
    }
}
