package com.shopnexus.cart.web;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.shopnexus.cart.internal.CartService;
import com.shopnexus.cart.internal.CartView;
import com.shopnexus.shared.security.AuthenticatedUser;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/cart")
@Tag(name = "Cart")
class CartController {

    private final CartService carts;

    CartController(CartService carts) {
        this.carts = carts;
    }

    record AddItem(@NotNull Long productId, @NotNull @Min(1) @Max(10) Integer qty) {
    }

    record SetQty(@NotNull @Min(0) @Max(10) Integer qty) {
    }

    record MergeRequest(@Size(max = 50) List<@Valid AddItem> items) {
    }

    @GetMapping
    CartView get(@AuthenticationPrincipal AuthenticatedUser user) {
        return carts.view(user.id());
    }

    @PostMapping("/items")
    CartView add(@AuthenticationPrincipal AuthenticatedUser user, @Valid @RequestBody AddItem body) {
        return carts.add(user.id(), body.productId(), body.qty());
    }

    @PutMapping("/items/{productId}")
    CartView setQty(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long productId,
            @Valid @RequestBody SetQty body) {
        return carts.setQuantity(user.id(), productId, body.qty());
    }

    @DeleteMapping("/items/{productId}")
    CartView remove(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long productId) {
        return carts.setQuantity(user.id(), productId, 0);
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void clear(@AuthenticationPrincipal AuthenticatedUser user) {
        carts.clear(user.id());
    }

    @PostMapping("/merge")
    CartView merge(@AuthenticationPrincipal AuthenticatedUser user, @Valid @RequestBody MergeRequest body) {
        Map<Long, Integer> lines = body.items() == null ? Map.of()
                : body.items().stream().collect(Collectors.toMap(AddItem::productId, AddItem::qty, Integer::sum));
        return carts.merge(user.id(), lines);
    }
}
