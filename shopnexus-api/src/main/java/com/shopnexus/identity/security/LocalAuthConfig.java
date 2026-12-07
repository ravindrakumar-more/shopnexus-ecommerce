package com.shopnexus.identity.security;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import javax.crypto.spec.SecretKeySpec;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.shopnexus.identity.internal.IdentityProperties;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/**
 * Local/test-only replacement for Auth0 ({@code SPRING_PROFILES_ACTIVE=local-auth}): HS256 tokens minted by
 * {@code POST /api/dev/token}. Never enable in production.
 */
@Configuration(proxyBeanMethods = false)
@Profile("local-auth")
class LocalAuthConfig {

    private static SecretKeySpec key(IdentityProperties props) {
        var secret = props.devJwtSecret();
        if (secret == null || secret.length() < 32) {
            throw new IllegalStateException("shopnexus.identity.dev-jwt-secret must be at least 32 characters");
        }
        return new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    @Bean
    JwtDecoder localJwtDecoder(IdentityProperties props) {
        return NimbusJwtDecoder.withSecretKey(key(props)).macAlgorithm(MacAlgorithm.HS256).build();
    }

    @Bean
    JwtEncoder localJwtEncoder(IdentityProperties props) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(key(props)));
    }

    @RestController
    @RequestMapping("/api/dev")
    @Profile("local-auth")
    static class DevTokenController {

        private final JwtEncoder encoder;
        private final IdentityProperties props;

        DevTokenController(JwtEncoder encoder, IdentityProperties props) {
            this.encoder = encoder;
            this.props = props;
        }

        record TokenRequest(@NotBlank @Email String email, String name, Boolean admin) {
        }

        record TokenResponse(String accessToken, long expiresIn) {
        }

        @PostMapping("/token")
        TokenResponse token(@Valid @RequestBody TokenRequest req) {
            var now = Instant.now();
            var claims = JwtClaimsSet.builder()
                    .subject("local|" + req.email().toLowerCase())
                    .issuedAt(now)
                    .expiresAt(now.plus(8, ChronoUnit.HOURS))
                    .claim(props.claim("email"), req.email().toLowerCase())
                    .claim(props.claim("email_verified"), true)
                    .claim(props.claim("name"), req.name() == null ? req.email() : req.name())
                    .claim(props.claim("roles"), Boolean.TRUE.equals(req.admin()) ? List.of("ADMIN") : List.of())
                    .build();
            var header = JwsHeader.with(MacAlgorithm.HS256).build();
            var token = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
            return new TokenResponse(token, 8 * 3600);
        }
    }
}
