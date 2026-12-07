package com.shopnexus.identity;

/** Read-only view of a user, safe to share across modules. */
public record UserSummary(Long id, String email, String fullName, String role) {
}
