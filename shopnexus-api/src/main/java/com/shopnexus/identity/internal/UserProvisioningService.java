package com.shopnexus.identity.internal;

import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import com.shopnexus.identity.UserRegistered;
import com.shopnexus.shared.security.AuthenticatedUser;

/**
 * Just-in-time provisioning: the first time an Auth0 subject calls the API a local user row is created from the
 * token claims. The resulting principal is cached by subject.
 */
@Service
public class UserProvisioningService {

    private static final Logger log = LoggerFactory.getLogger(UserProvisioningService.class);

    private final UserRepository users;
    private final IdentityProperties props;
    private final ApplicationEventPublisher events;
    private final TransactionTemplate tx;

    UserProvisioningService(UserRepository users, IdentityProperties props, ApplicationEventPublisher events,
            TransactionTemplate tx) {
        this.users = users;
        this.props = props;
        this.events = events;
        this.tx = tx;
    }

    public record TokenProfile(String subject, String email, boolean emailVerified, String name, String picture) {
    }

    @Cacheable(cacheNames = IdentityCaches.PRINCIPAL, key = "#profile.subject()")
    public AuthenticatedUser resolve(TokenProfile profile) {
        try {
            return tx.execute(status -> provision(profile));
        } catch (DataIntegrityViolationException race) {
            // two concurrent first requests for the same subject: the other one won, just read it
            log.debug("Concurrent provisioning of {}, re-reading", profile.subject());
            return tx.execute(status -> toPrincipal(users.findByAuthSubject(profile.subject()).orElseThrow()));
        }
    }

    private AuthenticatedUser provision(TokenProfile p) {
        var existing = users.findByAuthSubject(p.subject());
        if (existing.isPresent()) {
            var user = existing.get();
            user.touchLogin();
            return toPrincipal(user);
        }
        String email = p.email() == null ? null : p.email().toLowerCase();
        Role role = email != null && props.adminEmails().contains(email) ? Role.ADMIN : Role.CUSTOMER;
        var user = users.saveAndFlush(User.register(p.subject(), email, p.emailVerified(), displayName(p), p.picture(), role));
        events.publishEvent(new UserRegistered(user.getId(), user.getEmail(), user.getFullName()));
        log.info("Provisioned user {} ({}) with role {}", user.getId(), p.subject(), role);
        return toPrincipal(user);
    }

    static AuthenticatedUser toPrincipal(User u) {
        return new AuthenticatedUser(u.getId(), u.getAuthSubject(), u.getEmail(), u.getFullName(),
                Set.of(u.getRole().name()));
    }

    private static String displayName(TokenProfile p) {
        if (p.name() != null && !p.name().isBlank() && !p.name().equals(p.email())) return p.name();
        if (p.email() != null) {
            var local = p.email().split("@")[0].replaceAll("[._-]+", " ");
            return local.isBlank() ? "Shopper" : Character.toUpperCase(local.charAt(0)) + local.substring(1);
        }
        return "Shopper";
    }
}
