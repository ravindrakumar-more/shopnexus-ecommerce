package com.shopnexus.identity.web.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Profile fields from the Auth0 ID token / user edits. Email is only accepted while not yet verified. */
public record ProfileUpdateRequest(
        @Size(max = 150) String name,
        @Email @Size(max = 320) String email,
        @Size(max = 1024) String picture,
        @Pattern(regexp = "^\\+?\\d{10,15}$", message = "must be a valid phone number") String phone) {
}
