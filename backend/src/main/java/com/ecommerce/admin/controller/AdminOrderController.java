package com.ecommerce.admin.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ecommerce.admin.dto.AdminOrderQueryRequest;
import com.ecommerce.admin.service.AdminOrderService;
import com.ecommerce.common.annotation.AdminOnly;
import com.ecommerce.common.result.PageResult;
import com.ecommerce.common.result.Result;
import com.ecommerce.order.entity.Order;
import com.ecommerce.order.entity.OrderItem;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/orders")
@RequiredArgsConstructor
@Tag(name = "订单管理接口（管理员）", description = "订单查询、发货、退款管理")
@SecurityRequirement(name = "Bearer")
public class AdminOrderController {

    private final AdminOrderService adminOrderService;

    @GetMapping
    @Operation(summary = "分页查询订单列表", description = "管理员分页查询所有订单")
    @AdminOnly
    public Result<PageResult<Order>> list(AdminOrderQueryRequest request) {
        Page<Order> page = adminOrderService.listOrders(request);
        return Result.success(new PageResult<>(
                page.getRecords(), page.getTotal(), page.getCurrent(), page.getSize()
        ));
    }

    @GetMapping("/{id}")
    @Operation(summary = "获取订单详情", description = "管理员查看指定订单详情")
    @AdminOnly
    public Result<Order> detail(@PathVariable Long id) {
        return Result.success(adminOrderService.getOrder(id));
    }

    @GetMapping("/{id}/items")
    @Operation(summary = "获取订单商品明细", description = "管理员查看指定订单的商品列表")
    @AdminOnly
    public Result<List<OrderItem>> items(@PathVariable Long id) {
        return Result.success(adminOrderService.getOrderItems(id));
    }

    @PutMapping("/{id}/ship")
    @Operation(summary = "订单发货", description = "管理员标记订单为已发货")
    @AdminOnly
    public Result<Void> ship(@PathVariable Long id) {
        adminOrderService.shipOrder(id);
        return Result.success();
    }

    @PutMapping("/{id}/refund")
    @Operation(summary = "订单退款", description = "管理员处理订单退款")
    @AdminOnly
    public Result<Void> refund(@PathVariable Long id) {
        adminOrderService.refundOrder(id);
        return Result.success();
    }
}
