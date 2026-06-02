package com.ecommerce.cart.controller;

import com.ecommerce.cart.dto.CartAddRequest;
import com.ecommerce.cart.dto.CartItemVO;
import com.ecommerce.cart.dto.CartUpdateRequest;
import com.ecommerce.cart.service.CartService;
import com.ecommerce.common.result.Result;
import com.ecommerce.security.SecurityUserDetails;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/cart")
@RequiredArgsConstructor
public class CartController {

    private final CartService cartService;

    @GetMapping
    public Result<List<CartItemVO>> list(@AuthenticationPrincipal SecurityUserDetails userDetails) {
        return Result.success(cartService.listCartItems(userDetails.getUserId()));
    }

    @PostMapping
    public Result<Void> add(@AuthenticationPrincipal SecurityUserDetails userDetails,
                           @Valid @RequestBody CartAddRequest request) {
        cartService.addToCart(userDetails.getUserId(), request);
        return Result.success();
    }

    @PutMapping("/{id}")
    public Result<Void> update(@AuthenticationPrincipal SecurityUserDetails userDetails,
                               @PathVariable Long id,
                               @RequestBody CartUpdateRequest request) {
        cartService.updateCartItem(userDetails.getUserId(), id, request);
        return Result.success();
    }

    @DeleteMapping
    public Result<Void> delete(@AuthenticationPrincipal SecurityUserDetails userDetails,
                               @RequestBody List<Long> ids) {
        cartService.deleteCartItems(userDetails.getUserId(), ids);
        return Result.success();
    }

    @PutMapping("/checkAll")
    public Result<Void> checkAll(@AuthenticationPrincipal SecurityUserDetails userDetails,
                                @RequestParam Integer checked) {
        if (checked != 0 && checked != 1) {
            return Result.error(400, "checked参数只能为0或1");
        }
        cartService.toggleAllChecked(userDetails.getUserId(), checked);
        return Result.success();
    }
}
