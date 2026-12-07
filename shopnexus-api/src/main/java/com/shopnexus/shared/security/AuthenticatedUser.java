package com.shopnexus.shared.security;

import java.io.Serializable;
import java.util.Set;

/**
 * The application-level principal, resolved from the Auth0 access token by the identity module and available in
 * every module via {@code @AuthenticationPrincipal AuthenticatedUser user}.
 *
 * @param id      internal user id (identity.users.id) — what other modules store
 * @param subject Auth0 subject ("sub" claim)
 */
public record AuthenticatedUser(Long id, String subject, String email, String name, Set<String> roles)
        implements Serializable {

    public static final String ROLE_ADMIN = "ADMIN";
    public static final String ROLE_CUSTOMER = "CUSTOMER";

    public boolean isAdmin() {
        return roles.contains(ROLE_ADMIN);
    }
}
