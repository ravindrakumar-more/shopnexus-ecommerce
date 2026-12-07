package com.shopnexus.order.web;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.shopnexus.order.OrderStatus;
import com.shopnexus.order.internal.OrderService;
import com.shopnexus.order.web.dto.OrderDto;
import com.shopnexus.shared.security.AuthenticatedUser;
import com.shopnexus.shared.web.PageResponse;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/admin/orders")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin · Orders")
class AdminOrderController {

    private final OrderService orders;

    AdminOrderController(OrderService orders) {
        this.orders = orders;
    }

    @GetMapping
    PageResponse<OrderDto> search(@RequestParam(required = false) String status,
            @RequestParam(required = false) String q, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        var s = status == null || status.isBlank() ? null : OrderStatus.valueOf(status.toUpperCase());
        return orders.adminSearch(s, q, page, size);
    }

    @GetMapping("/{orderNumber}")
    OrderDto get(@PathVariable String orderNumber) {
        return orders.adminGet(orderNumber);
    }

    record StatusChange(@NotNull OrderStatus status, @Size(max = 200) String note) {
    }

    @PatchMapping("/{orderNumber}/status")
    OrderDto changeStatus(@PathVariable String orderNumber, @Valid @RequestBody StatusChange body,
            @AuthenticationPrincipal AuthenticatedUser admin) {
        return orders.adminChangeStatus(orderNumber, body.status(), body.note(), admin.subject());
    }
}
