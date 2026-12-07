package com.shopnexus.identity.web.dto;

import com.shopnexus.identity.internal.Address;

public record AddressDto(Long id, String label, String fullName, String phone, String line1, String line2,
        String city, String state, String pincode, boolean isDefault) {

    public static AddressDto from(Address a) {
        return new AddressDto(a.getId(), a.getLabel(), a.getFullName(), a.getPhone(), a.getLine1(), a.getLine2(),
                a.getCity(), a.getState(), a.getPincode(), a.isDefaultAddress());
    }
}
