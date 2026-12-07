package com.shopnexus.notification.web;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.shopnexus.notification.internal.NotificationAdmin;
import com.shopnexus.notification.internal.NotificationAdmin.NotificationView;
import com.shopnexus.shared.web.PageResponse;

import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/admin/notifications")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin · Notifications")
class AdminNotificationController {

    private final NotificationAdmin notifications;

    AdminNotificationController(NotificationAdmin notifications) {
        this.notifications = notifications;
    }

    @GetMapping
    PageResponse<NotificationView> list(@RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return notifications.list(status, page, size);
    }
}
