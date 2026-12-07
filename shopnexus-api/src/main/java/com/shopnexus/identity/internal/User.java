package com.shopnexus.identity.internal;

import java.time.Instant;

import com.shopnexus.shared.persistence.AuditedEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "users", schema = "identity")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class User extends AuditedEntity {

    public enum Status { ACTIVE, BLOCKED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "auth_subject", nullable = false, unique = true, length = 191)
    private String authSubject;

    @Column(length = 320, unique = true)
    private String email;

    @Column(name = "email_verified", nullable = false)
    private boolean emailVerified;

    @Column(name = "full_name", nullable = false, length = 150)
    private String fullName;

    @Column(name = "avatar_url", length = 1024)
    private String avatarUrl;

    @Column(length = 20)
    private String phone;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role = Role.CUSTOMER;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status = Status.ACTIVE;

    @Column(name = "last_login_at")
    private Instant lastLoginAt;

    public static User register(String subject, String email, boolean emailVerified, String fullName, String avatarUrl,
            Role role) {
        var u = new User();
        u.authSubject = subject;
        u.email = email;
        u.emailVerified = emailVerified;
        u.fullName = fullName;
        u.avatarUrl = avatarUrl;
        u.role = role;
        u.lastLoginAt = Instant.now();
        return u;
    }

    public void updateProfile(String fullName, String email, boolean emailVerified, String avatarUrl, String phone) {
        if (fullName != null && !fullName.isBlank()) this.fullName = fullName.trim();
        if (email != null && !email.isBlank() && (this.email == null || !this.emailVerified)) {
            this.email = email.trim().toLowerCase();
            this.emailVerified = emailVerified;
        }
        if (avatarUrl != null) this.avatarUrl = avatarUrl;
        if (phone != null) this.phone = phone;
    }

    public void touchLogin() {
        this.lastLoginAt = Instant.now();
    }

    public void changeRole(Role role) {
        this.role = role;
    }

    public void changeStatus(Status status) {
        this.status = status;
    }
}
