package com.shopnexus.order.web;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.shopnexus.order.internal.CheckoutService;
import com.shopnexus.order.internal.OrderService;
import com.shopnexus.order.web.dto.CheckoutRequest;
import com.shopnexus.order.web.dto.CheckoutResponse;
import com.shopnexus.order.web.dto.OrderDto;
import com.shopnexus.shared.security.AuthenticatedUser;
import com.shopnexus.shared.web.PageResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/orders")
@Tag(name = "Orders")
class OrderController {

    private final CheckoutService checkout;
    private final OrderService orders;

    OrderController(CheckoutService checkout, OrderService orders) {
        this.checkout = checkout;
        this.orders = orders;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Checkout the server-side cart", description = "Prices the cart, reserves stock and starts the payment")
    CheckoutResponse checkout(@AuthenticationPrincipal AuthenticatedUser user, @Valid @RequestBody CheckoutRequest req) {
        return checkout.checkout(user, req);
    }

    @GetMapping
    PageResponse<OrderDto> mine(@AuthenticationPrincipal AuthenticatedUser user,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return orders.myOrders(user.id(), page, size);
    }

    @GetMapping("/{orderNumber}")
    OrderDto get(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable String orderNumber) {
        return orders.myOrder(user, orderNumber);
    }

    record CancelRequest(@Size(max = 200) String reason) {
    }

    @PostMapping("/{orderNumber}/cancel")
    @Operation(summary = "Cancel an order that has not shipped yet (stock is restocked, payment refunded)")
    OrderDto cancel(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable String orderNumber,
            @Valid @RequestBody(required = false) CancelRequest body) {
        return orders.cancelByCustomer(user, orderNumber, body == null ? null : body.reason());
    }
}
