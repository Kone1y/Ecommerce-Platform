package com.ecommerce.user.controller;

import com.ecommerce.common.result.Result;
import com.ecommerce.security.SecurityUserDetails;
import com.ecommerce.user.dto.AddressRequest;
import com.ecommerce.user.entity.UserAddress;
import com.ecommerce.user.service.AddressService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/addresses")
@RequiredArgsConstructor
@Tag(name = "收货地址接口", description = "收货地址的增删改查")
@SecurityRequirement(name = "Bearer")
public class AddressController {

    private final AddressService addressService;

    @GetMapping
    @Operation(summary = "获取收货地址列表", description = "查询当前用户的所有收货地址")
    public Result<List<UserAddress>> list(@AuthenticationPrincipal SecurityUserDetails userDetails) {
        return Result.success(addressService.listByUserId(userDetails.getUserId()));
    }

    @GetMapping("/default")
    @Operation(summary = "获取默认收货地址", description = "查询当前用户的默认收货地址")
    public Result<UserAddress> getDefault(@AuthenticationPrincipal SecurityUserDetails userDetails) {
        return Result.success(addressService.getDefaultAddress(userDetails.getUserId()));
    }

    @PostMapping
    @Operation(summary = "新增收货地址", description = "为当前用户添加一条新的收货地址")
    public Result<Long> add(@AuthenticationPrincipal SecurityUserDetails userDetails,
                            @Valid @RequestBody AddressRequest request) {
        return Result.success(addressService.addAddress(userDetails.getUserId(), request));
    }

    @PutMapping("/{id}")
    @Operation(summary = "修改收货地址", description = "修改指定ID的收货地址信息")
    public Result<Void> update(@AuthenticationPrincipal SecurityUserDetails userDetails,
                               @PathVariable Long id,
                               @Valid @RequestBody AddressRequest request) {
        addressService.updateAddress(userDetails.getUserId(), id, request);
        return Result.success();
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "删除收货地址", description = "删除指定ID的收货地址")
    public Result<Void> delete(@AuthenticationPrincipal SecurityUserDetails userDetails,
                               @PathVariable Long id) {
        addressService.deleteAddress(userDetails.getUserId(), id);
        return Result.success();
    }
}
