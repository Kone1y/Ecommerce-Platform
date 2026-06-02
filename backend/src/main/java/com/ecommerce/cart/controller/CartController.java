package com.ecommerce.cart.controller;

import com.ecommerce.cart.dto.CartAddRequest;
import com.ecommerce.cart.dto.CartItemVO;
import com.ecommerce.cart.dto.CartUpdateRequest;
import com.ecommerce.cart.service.CartService;
import com.ecommerce.common.result.Result;
import com.ecommerce.security.SecurityUserDetails;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/cart")
@RequiredArgsConstructor
@Tag(name = "购物车接口", description = "购物车的增删改查与全选操作")
@SecurityRequirement(name = "Bearer")
public class CartController {

    private final CartService cartService;

    @GetMapping
    @Operation(summary = "获取购物车列表", description = "查询当前用户的购物车商品列表")
    public Result<List<CartItemVO>> list(@AuthenticationPrincipal SecurityUserDetails userDetails) {
        return Result.success(cartService.listCartItems(userDetails.getUserId()));
    }

    @PostMapping
    @Operation(summary = "添加商品到购物车", description = "将指定SKU商品加入当前用户购物车")
    public Result<Void> add(@AuthenticationPrincipal SecurityUserDetails userDetails,
                           @Valid @RequestBody CartAddRequest request) {
        cartService.addToCart(userDetails.getUserId(), request);
        return Result.success();
    }

    @PutMapping("/{id}")
    @Operation(summary = "更新购物车商品", description = "修改购物车中指定商品的数量")
    public Result<Void> update(@AuthenticationPrincipal SecurityUserDetails userDetails,
                               @PathVariable Long id,
                               @RequestBody CartUpdateRequest request) {
        cartService.updateCartItem(userDetails.getUserId(), id, request);
        return Result.success();
    }

    @DeleteMapping
    @Operation(summary = "删除购物车商品", description = "从购物车中移除指定商品")
    public Result<Void> delete(@AuthenticationPrincipal SecurityUserDetails userDetails,
                               @RequestBody List<Long> ids) {
        cartService.deleteCartItems(userDetails.getUserId(), ids);
        return Result.success();
    }

    @PutMapping("/checkAll")
    @Operation(summary = "全选或取消全选", description = "设置购物车中所有商品的选中状态")
    public Result<Void> checkAll(@AuthenticationPrincipal SecurityUserDetails userDetails,
                                @RequestParam Integer checked) {
        if (checked != 0 && checked != 1) {
            return Result.error(400, "checked参数只能为0或1");
        }
        cartService.toggleAllChecked(userDetails.getUserId(), checked);
        return Result.success();
    }
}
