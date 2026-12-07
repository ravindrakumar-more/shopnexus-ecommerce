package com.shopnexus.identity.web;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.shopnexus.identity.internal.Role;
import com.shopnexus.identity.internal.UserService;
import com.shopnexus.identity.web.dto.UserDto;
import com.shopnexus.shared.security.AuthenticatedUser;
import com.shopnexus.shared.web.PageResponse;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.NotNull;

@RestController
@RequestMapping("/api/admin/users")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin · Users")
class AdminUserController {

    private final UserService users;

    AdminUserController(UserService users) {
        this.users = users;
    }

    @GetMapping
    PageResponse<UserDto> list(@RequestParam(required = false) String q, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return users.listUsers(q, page, size);
    }

    record RoleChange(@NotNull Role role) {
    }

    @PatchMapping("/{id}/role")
    UserDto changeRole(@PathVariable Long id, @RequestBody RoleChange body, @AuthenticationPrincipal AuthenticatedUser me) {
        return users.changeRole(id, body.role(), me.id());
    }
}
