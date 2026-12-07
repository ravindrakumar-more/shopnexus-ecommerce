package com.shopnexus.identity;

/** Published once, when a user signs in for the first time. */
public record UserRegistered(Long userId, String email, String fullName) {
}
