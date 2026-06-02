package com.ecommerce.order.controller;

import com.ecommerce.common.result.PageResult;
import com.ecommerce.common.result.Result;
import com.ecommerce.order.dto.CreateOrderRequest;
import com.ecommerce.order.dto.OrderDetailVO;
import com.ecommerce.order.dto.OrderListVO;
import com.ecommerce.order.entity.Order;
import com.ecommerce.order.service.OrderService;
import com.ecommerce.security.SecurityUserDetails;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
@Tag(name = "订单接口", description = "订单创建、取消、完成、查询与发货")
@SecurityRequirement(name = "Bearer")
public class OrderController {

    private final OrderService orderService;

    @PostMapping
    @Operation(summary = "创建订单", description = "用户提交订单，从购物车指定商品创建")
    public Result<Order> createOrder(@AuthenticationPrincipal SecurityUserDetails userDetails,
                                     @Valid @RequestBody CreateOrderRequest request) {
        Order order = orderService.createOrder(userDetails.getUserId(), request);
        return Result.success(order);
    }

    @PutMapping("/{id}/cancel")
    @Operation(summary = "取消订单", description = "用户取消指定订单")
    public Result<Void> cancelOrder(@AuthenticationPrincipal SecurityUserDetails userDetails,
                                     @PathVariable Long id) {
        orderService.cancelOrder(userDetails.getUserId(), id);
        return Result.success();
    }

    @PutMapping("/{id}/complete")
    @Operation(summary = "确认收货", description = "用户确认订单已收货，将订单标记为完成")
    public Result<Void> completeOrder(@AuthenticationPrincipal SecurityUserDetails userDetails,
                                      @PathVariable Long id) {
        orderService.completeOrder(userDetails.getUserId(), id);
        return Result.success();
    }

    @GetMapping
    @Operation(summary = "查询订单列表", description = "分页查询当前用户的订单列表，支持按状态筛选")
    public Result<PageResult<OrderListVO>> listOrders(@AuthenticationPrincipal SecurityUserDetails userDetails,
                                                     @RequestParam(required = false) Integer status,
                                                     @RequestParam(defaultValue = "1") int page,
                                                     @RequestParam(defaultValue = "10") int size) {
        return Result.success(orderService.listOrders(userDetails.getUserId(), status, page, size));
    }

    @GetMapping("/{id}")
    @Operation(summary = "获取订单详情", description = "查询指定订单的详细信息")
    public Result<OrderDetailVO> getOrderDetail(@AuthenticationPrincipal SecurityUserDetails userDetails,
                                                @PathVariable Long id) {
        return Result.success(orderService.getOrderDetail(userDetails.getUserId(), id));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/admin/{id}/ship")
    @Operation(summary = "管理员发货", description = "管理员标记订单为已发货")
    public Result<Void> shipOrder(@PathVariable Long id) {
        orderService.shipOrder(id);
        return Result.success();
    }
}
