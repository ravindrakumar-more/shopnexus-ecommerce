package com.shopnexus.identity;

import java.util.Optional;

/** Public API of the identity module for other modules. */
public interface IdentityApi {

    Optional<UserSummary> findUser(Long userId);

    long countUsers();
}
