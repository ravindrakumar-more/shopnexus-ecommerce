package com.shopnexus.order.web.dto;

import com.shopnexus.payment.PaymentMethod;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CheckoutRequest(@NotNull @Valid AddressInput address, @NotNull PaymentMethod paymentMethod) {

    public record AddressInput(
            @NotBlank @Size(max = 150) String fullName,
            @NotBlank @Pattern(regexp = "^\\+?\\d{10,15}$", message = "must be a valid phone number") String phone,
            @NotBlank @Size(max = 255) String line1,
            @Size(max = 255) String line2,
            @NotBlank @Size(max = 100) String city,
            @NotBlank @Size(max = 100) String state,
            @NotBlank @Pattern(regexp = "^\\d{6}$", message = "must be a 6 digit pincode") String pincode) {
    }
}
