package com.ecommerce.user.controller;

import com.ecommerce.common.result.Result;
import com.ecommerce.security.SecurityUserDetails;
import com.ecommerce.user.dto.AddressRequest;
import com.ecommerce.user.entity.UserAddress;
import com.ecommerce.user.service.AddressService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/addresses")
@RequiredArgsConstructor
public class AddressController {

    private final AddressService addressService;

    @GetMapping
    public Result<List<UserAddress>> list(@AuthenticationPrincipal SecurityUserDetails userDetails) {
        return Result.success(addressService.listByUserId(userDetails.getUserId()));
    }

    @GetMapping("/default")
    public Result<UserAddress> getDefault(@AuthenticationPrincipal SecurityUserDetails userDetails) {
        return Result.success(addressService.getDefaultAddress(userDetails.getUserId()));
    }

    @PostMapping
    public Result<Long> add(@AuthenticationPrincipal SecurityUserDetails userDetails,
                            @Valid @RequestBody AddressRequest request) {
        return Result.success(addressService.addAddress(userDetails.getUserId(), request));
    }

    @PutMapping("/{id}")
    public Result<Void> update(@AuthenticationPrincipal SecurityUserDetails userDetails,
                               @PathVariable Long id,
                               @Valid @RequestBody AddressRequest request) {
        addressService.updateAddress(userDetails.getUserId(), id, request);
        return Result.success();
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@AuthenticationPrincipal SecurityUserDetails userDetails,
                               @PathVariable Long id) {
        addressService.deleteAddress(userDetails.getUserId(), id);
        return Result.success();
    }
}
