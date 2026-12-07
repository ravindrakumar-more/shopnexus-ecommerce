package com.shopnexus.identity.web;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.shopnexus.identity.internal.UserService;
import com.shopnexus.identity.web.dto.AddressDto;
import com.shopnexus.identity.web.dto.AddressRequest;
import com.shopnexus.identity.web.dto.ProfileUpdateRequest;
import com.shopnexus.identity.web.dto.UserDto;
import com.shopnexus.shared.security.AuthenticatedUser;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/me")
@Tag(name = "Me", description = "The signed-in user's profile and addresses")
class MeController {

    private final UserService users;

    MeController(UserService users) {
        this.users = users;
    }

    @GetMapping
    @Operation(summary = "Current user (provisioned from the Auth0 token on first call)")
    UserDto me(@AuthenticationPrincipal AuthenticatedUser user) {
        return users.me(user.id());
    }

    @PutMapping
    @Operation(summary = "Sync profile details from the Auth0 ID token or user edits")
    UserDto updateProfile(@AuthenticationPrincipal AuthenticatedUser user, Authentication auth,
            @Valid @RequestBody ProfileUpdateRequest req) {
        boolean verified = auth.getCredentials() instanceof Jwt jwt && Boolean.TRUE.equals(jwt.getClaimAsBoolean("email_verified"));
        return users.updateProfile(user.id(), user.subject(), req, verified);
    }

    @GetMapping("/addresses")
    List<AddressDto> addresses(@AuthenticationPrincipal AuthenticatedUser user) {
        return users.addresses(user.id());
    }

    @PostMapping("/addresses")
    @ResponseStatus(HttpStatus.CREATED)
    AddressDto addAddress(@AuthenticationPrincipal AuthenticatedUser user, @Valid @RequestBody AddressRequest req) {
        return users.addAddress(user.id(), req);
    }

    @PutMapping("/addresses/{id}")
    AddressDto updateAddress(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long id,
            @Valid @RequestBody AddressRequest req) {
        return users.updateAddress(user.id(), id, req);
    }

    @DeleteMapping("/addresses/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteAddress(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long id) {
        users.deleteAddress(user.id(), id);
    }
}
