package com.shopnexus.identity.internal;

import java.util.List;
import java.util.Optional;

import org.springframework.cache.annotation.CacheEvict;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.shopnexus.identity.IdentityApi;
import com.shopnexus.identity.UserSummary;
import com.shopnexus.identity.web.dto.AddressDto;
import com.shopnexus.identity.web.dto.AddressRequest;
import com.shopnexus.identity.web.dto.ProfileUpdateRequest;
import com.shopnexus.identity.web.dto.UserDto;
import com.shopnexus.shared.error.BusinessRuleException;
import com.shopnexus.shared.error.NotFoundException;
import com.shopnexus.shared.web.PageResponse;

@Service
@Transactional(readOnly = true)
public class UserService implements IdentityApi {

    private static final int MAX_ADDRESSES = 10;

    private final UserRepository users;
    private final AddressRepository addresses;

    UserService(UserRepository users, AddressRepository addresses) {
        this.users = users;
        this.addresses = addresses;
    }

    @Override
    public Optional<UserSummary> findUser(Long userId) {
        return users.findById(userId).map(UserService::summary);
    }

    @Override
    public long countUsers() {
        return users.count();
    }

    public UserDto me(Long userId) {
        return UserDto.from(load(userId));
    }

    @Transactional
    @CacheEvict(cacheNames = IdentityCaches.PRINCIPAL, key = "#subject")
    public UserDto updateProfile(Long userId, String subject, ProfileUpdateRequest req, boolean tokenEmailVerified) {
        var user = load(userId);
        user.updateProfile(req.name(), req.email(), tokenEmailVerified, req.picture(), req.phone());
        return UserDto.from(user);
    }

    public List<AddressDto> addresses(Long userId) {
        return addresses.findByUserIdOrderByDefaultAddressDescUpdatedAtDesc(userId).stream().map(AddressDto::from).toList();
    }

    @Transactional
    public AddressDto addAddress(Long userId, AddressRequest req) {
        if (addresses.countByUserId(userId) >= MAX_ADDRESSES) {
            throw new BusinessRuleException("address-limit", "You can save at most " + MAX_ADDRESSES + " addresses");
        }
        var address = new Address(load(userId));
        boolean first = addresses.countByUserId(userId) == 0;
        apply(address, req, userId, first || req.isMakeDefault());
        return AddressDto.from(addresses.save(address));
    }

    @Transactional
    public AddressDto updateAddress(Long userId, Long addressId, AddressRequest req) {
        var address = addresses.findByIdAndUserId(addressId, userId).orElseThrow(() -> new NotFoundException("Address", addressId));
        apply(address, req, userId, req.isMakeDefault() || address.isDefaultAddress());
        return AddressDto.from(address);
    }

    @Transactional
    public void deleteAddress(Long userId, Long addressId) {
        var address = addresses.findByIdAndUserId(addressId, userId).orElseThrow(() -> new NotFoundException("Address", addressId));
        addresses.delete(address);
    }

    public PageResponse<UserDto> listUsers(String q, int page, int size) {
        var p = users.search(q == null || q.isBlank() ? null : q.trim(),
                PageRequest.of(page, Math.min(size, 100), Sort.by(Sort.Direction.DESC, "createdAt")));
        return PageResponse.of(p, UserDto::from);
    }

    @Transactional
    @CacheEvict(cacheNames = IdentityCaches.PRINCIPAL, allEntries = true)
    public UserDto changeRole(Long userId, Role role, Long actingUserId) {
        if (userId.equals(actingUserId) && role != Role.ADMIN) {
            throw new BusinessRuleException("self-demotion", "Admins cannot remove their own admin role");
        }
        var user = load(userId);
        user.changeRole(role);
        return UserDto.from(user);
    }

    private void apply(Address a, AddressRequest r, Long userId, boolean makeDefault) {
        if (makeDefault && !a.isDefaultAddress()) addresses.clearDefault(userId);
        a.setLabel(r.label());
        a.setFullName(r.fullName().trim());
        a.setPhone(r.phone().trim());
        a.setLine1(r.line1().trim());
        a.setLine2(r.line2());
        a.setCity(r.city().trim());
        a.setState(r.state().trim());
        a.setPincode(r.pincode().trim());
        a.setDefaultAddress(makeDefault);
    }

    private User load(Long id) {
        return users.findById(id).orElseThrow(() -> new NotFoundException("User", id));
    }

    private static UserSummary summary(User u) {
        return new UserSummary(u.getId(), u.getEmail(), u.getFullName(), u.getRole().name());
    }
}
