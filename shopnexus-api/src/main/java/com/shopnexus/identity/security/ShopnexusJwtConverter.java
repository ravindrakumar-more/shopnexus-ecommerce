package com.shopnexus.identity.security;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

import com.shopnexus.identity.internal.IdentityProperties;
import com.shopnexus.identity.internal.UserProvisioningService;
import com.shopnexus.identity.internal.UserProvisioningService.TokenProfile;
import com.shopnexus.shared.security.AuthenticatedUser;

/**
 * Maps a validated Auth0 access token to an {@link AuthenticatedUser}. Roles are the union of the role stored in
 * the database and the roles an Auth0 Action put into the namespaced {@code roles} claim.
 */
@Component
class ShopnexusJwtConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    private final UserProvisioningService provisioning;
    private final IdentityProperties props;

    ShopnexusJwtConverter(UserProvisioningService provisioning, IdentityProperties props) {
        this.provisioning = provisioning;
        this.props = props;
    }

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        var profile = new TokenProfile(jwt.getSubject(),
                firstNonNull(jwt.getClaimAsString(props.claim("email")), jwt.getClaimAsString("email")),
                Boolean.TRUE.equals(firstNonNull(jwt.getClaimAsBoolean(props.claim("email_verified")),
                        jwt.getClaimAsBoolean("email_verified"))),
                firstNonNull(jwt.getClaimAsString(props.claim("name")), jwt.getClaimAsString("name")),
                firstNonNull(jwt.getClaimAsString(props.claim("picture")), jwt.getClaimAsString("picture")));
        var user = provisioning.resolve(profile);

        Set<String> roles = new HashSet<>(user.roles());
        roles.addAll(claimRoles(jwt));
        var principal = new AuthenticatedUser(user.id(), user.subject(), user.email(), user.name(), Set.copyOf(roles));
        var authorities = roles.stream().map(r -> new SimpleGrantedAuthority("ROLE_" + r)).toList();
        return new AuthenticatedUserToken(principal, jwt, authorities);
    }

    private Collection<String> claimRoles(Jwt jwt) {
        List<String> raw = jwt.getClaimAsStringList(props.claim("roles"));
        return raw == null ? List.of() : raw.stream().map(String::toUpperCase).toList();
    }

    private static <T> T firstNonNull(T a, T b) {
        return a != null ? a : b;
    }
}
