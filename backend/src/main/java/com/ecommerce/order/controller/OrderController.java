package com.ecommerce.order.controller;

import com.ecommerce.common.result.PageResult;
import com.ecommerce.common.result.Result;
import com.ecommerce.order.dto.CreateOrderRequest;
import com.ecommerce.order.dto.OrderDetailVO;
import com.ecommerce.order.dto.OrderListVO;
import com.ecommerce.order.entity.Order;
import com.ecommerce.order.service.OrderService;
import com.ecommerce.security.SecurityUserDetails;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    @PostMapping
    public Result<Order> createOrder(@AuthenticationPrincipal SecurityUserDetails userDetails,
                                     @Valid @RequestBody CreateOrderRequest request) {
        Order order = orderService.createOrder(userDetails.getUserId(), request);
        return Result.success(order);
    }

    @PutMapping("/{id}/cancel")
    public Result<Void> cancelOrder(@AuthenticationPrincipal SecurityUserDetails userDetails,
                                     @PathVariable Long id) {
        orderService.cancelOrder(userDetails.getUserId(), id);
        return Result.success();
    }

    @PutMapping("/{id}/complete")
    public Result<Void> completeOrder(@AuthenticationPrincipal SecurityUserDetails userDetails,
                                      @PathVariable Long id) {
        orderService.completeOrder(userDetails.getUserId(), id);
        return Result.success();
    }

    @GetMapping
    public Result<PageResult<OrderListVO>> listOrders(@AuthenticationPrincipal SecurityUserDetails userDetails,
                                                     @RequestParam(required = false) Integer status,
                                                     @RequestParam(defaultValue = "1") int page,
                                                     @RequestParam(defaultValue = "10") int size) {
        return Result.success(orderService.listOrders(userDetails.getUserId(), status, page, size));
    }

    @GetMapping("/{id}")
    public Result<OrderDetailVO> getOrderDetail(@AuthenticationPrincipal SecurityUserDetails userDetails,
                                                @PathVariable Long id) {
        return Result.success(orderService.getOrderDetail(userDetails.getUserId(), id));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/admin/{id}/ship")
    public Result<Void> shipOrder(@PathVariable Long id) {
        orderService.shipOrder(id);
        return Result.success();
    }
}
