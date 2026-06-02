package com.ecommerce.cart.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.ecommerce.cart.dto.CartAddRequest;
import com.ecommerce.cart.dto.CartItemVO;
import com.ecommerce.cart.dto.CartUpdateRequest;
import com.ecommerce.cart.entity.CartItem;
import com.ecommerce.cart.mapper.CartMapper;
import com.ecommerce.common.exception.BizException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CartService {

    private final CartMapper cartMapper;

    @Transactional
    public void addToCart(Long userId, CartAddRequest request) {
        CartItem existing = cartMapper.selectOne(
                new LambdaQueryWrapper<CartItem>()
                        .eq(CartItem::getUserId, userId)
                        .eq(CartItem::getSkuId, request.getSkuId())
        );
        if (existing != null) {
            existing.setQuantity(existing.getQuantity() + (request.getQuantity() != null ? request.getQuantity() : 1));
            cartMapper.updateById(existing);
        } else {
            CartItem cartItem = new CartItem();
            cartItem.setUserId(userId);
            cartItem.setProductId(request.getProductId());
            cartItem.setSkuId(request.getSkuId());
            cartItem.setQuantity(request.getQuantity() != null ? request.getQuantity() : 1);
            cartItem.setChecked(1);
            cartMapper.insert(cartItem);
        }
    }

    public void updateCartItem(Long userId, Long cartItemId, CartUpdateRequest request) {
        CartItem existing = cartMapper.selectById(cartItemId);
        if (existing == null || !existing.getUserId().equals(userId)) {
            throw new BizException(404, "购物车项不存在");
        }

        if (request.getQuantity() != null) {
            existing.setQuantity(request.getQuantity());
        }
        if (request.getChecked() != null) {
            existing.setChecked(request.getChecked());
        }

        cartMapper.updateById(existing);
    }

    @Transactional
    public void deleteCartItems(Long userId, List<Long> cartItemIds) {
        cartMapper.delete(
                new LambdaQueryWrapper<CartItem>()
                        .eq(CartItem::getUserId, userId)
                        .in(CartItem::getId, cartItemIds)
        );
    }

    public void toggleAllChecked(Long userId, Integer checked) {
        cartMapper.update(null,
                new LambdaUpdateWrapper<CartItem>()
                        .eq(CartItem::getUserId, userId)
                        .set(CartItem::getChecked, checked)
        );
    }

    public List<CartItemVO> listCartItems(Long userId) {
        return cartMapper.selectCartItemList(userId);
    }

    public List<CartItem> listByIds(Long userId, List<Long> cartItemIds) {
        return cartMapper.selectList(
                new LambdaQueryWrapper<CartItem>()
                        .eq(CartItem::getUserId, userId)
                        .in(CartItem::getId, cartItemIds)
        );
    }

    @Transactional
    public void removeCheckedItems(Long userId, List<Long> cartItemIds) {
        if (cartItemIds != null && !cartItemIds.isEmpty()) {
            cartMapper.delete(
                    new LambdaQueryWrapper<CartItem>()
                            .eq(CartItem::getUserId, userId)
                            .in(CartItem::getId, cartItemIds)
            );
        }
    }
}
