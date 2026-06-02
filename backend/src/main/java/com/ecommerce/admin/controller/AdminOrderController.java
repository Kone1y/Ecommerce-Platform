package com.ecommerce.admin.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ecommerce.admin.dto.AdminOrderQueryRequest;
import com.ecommerce.admin.service.AdminOrderService;
import com.ecommerce.common.annotation.AdminOnly;
import com.ecommerce.common.result.PageResult;
import com.ecommerce.common.result.Result;
import com.ecommerce.order.entity.Order;
import com.ecommerce.order.entity.OrderItem;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/orders")
@RequiredArgsConstructor
public class AdminOrderController {

    private final AdminOrderService adminOrderService;

    @GetMapping
    @AdminOnly
    public Result<PageResult<Order>> list(AdminOrderQueryRequest request) {
        Page<Order> page = adminOrderService.listOrders(request);
        return Result.success(new PageResult<>(
                page.getRecords(), page.getTotal(), page.getCurrent(), page.getSize()
        ));
    }

    @GetMapping("/{id}")
    @AdminOnly
    public Result<Order> detail(@PathVariable Long id) {
        return Result.success(adminOrderService.getOrder(id));
    }

    @GetMapping("/{id}/items")
    @AdminOnly
    public Result<List<OrderItem>> items(@PathVariable Long id) {
        return Result.success(adminOrderService.getOrderItems(id));
    }

    @PutMapping("/{id}/ship")
    @AdminOnly
    public Result<Void> ship(@PathVariable Long id) {
        adminOrderService.shipOrder(id);
        return Result.success();
    }

    @PutMapping("/{id}/refund")
    @AdminOnly
    public Result<Void> refund(@PathVariable Long id) {
        adminOrderService.refundOrder(id);
        return Result.success();
    }
}
