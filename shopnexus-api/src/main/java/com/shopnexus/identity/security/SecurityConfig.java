package com.shopnexus.identity.security;

import static org.springframework.security.config.Customizer.withDefaults;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Stateless resource server: every protected call carries an Auth0 access token (validated for issuer and
 * audience by Spring Boot's {@code spring.security.oauth2.resourceserver.jwt.*} settings).
 */
@Configuration(proxyBeanMethods = false)
@EnableMethodSecurity
class SecurityConfig {

    @Bean
    SecurityFilterChain apiSecurity(HttpSecurity http, ShopnexusJwtConverter jwtConverter) throws Exception {
        http
            .csrf(csrf -> csrf.disable())          // bearer tokens only, no cookies → CSRF not applicable
            .cors(withDefaults())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/products/**", "/api/categories/**").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/payments/webhooks/**").permitAll()
                .requestMatchers("/api/dev/**").permitAll()   // controller only exists with the local-auth profile
                .requestMatchers("/actuator/health/**", "/actuator/info", "/actuator/prometheus").permitAll() // scraped by Prometheus (not routed by nginx)
                .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                .requestMatchers("/api/admin/**", "/actuator/**").hasRole("ADMIN")
                .requestMatchers("/api/**").authenticated()
                // everything else is the (optionally bundled) single-page app and its static assets
                .anyRequest().permitAll())
            .oauth2ResourceServer(oauth -> oauth.jwt(jwt -> jwt.jwtAuthenticationConverter(jwtConverter)));
        return http.build();
    }
}
