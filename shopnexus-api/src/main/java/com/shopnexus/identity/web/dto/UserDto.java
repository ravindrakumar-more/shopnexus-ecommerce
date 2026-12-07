package com.shopnexus.identity.web.dto;

import java.time.Instant;

import com.shopnexus.identity.internal.User;

public record UserDto(Long id, String name, String email, String initials, String avatarUrl, String phone,
        String role, String status, Instant createdAt, Instant lastLoginAt) {

    public static UserDto from(User u) {
        return new UserDto(u.getId(), u.getFullName(), u.getEmail(), initials(u.getFullName()), u.getAvatarUrl(),
                u.getPhone(), u.getRole().name(), u.getStatus().name(), u.getCreatedAt(), u.getLastLoginAt());
    }

    static String initials(String name) {
        if (name == null || name.isBlank()) return "?";
        var sb = new StringBuilder();
        for (String part : name.trim().split("\\s+")) {
            if (sb.length() == 2) break;
            sb.append(Character.toUpperCase(part.charAt(0)));
        }
        return sb.toString();
    }
}
