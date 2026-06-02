package com.ecommerce.admin.controller;

import com.ecommerce.admin.dto.*;
import com.ecommerce.admin.service.StatisticsService;
import com.ecommerce.common.annotation.AdminOnly;
import com.ecommerce.common.result.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final StatisticsService statisticsService;

    @GetMapping("/overview")
    @AdminOnly
    public Result<DashboardOverviewVO> overview() {
        return Result.success(statisticsService.getOverview());
    }

    @GetMapping("/sales-trend")
    @AdminOnly
    public Result<List<SalesTrendVO>> salesTrend(
            @RequestParam(defaultValue = "7") int days) {
        return Result.success(statisticsService.getSalesTrend(days));
    }

    @GetMapping("/top-products")
    @AdminOnly
    public Result<List<TopProductVO>> topProducts(
            @RequestParam(defaultValue = "10") int limit) {
        return Result.success(statisticsService.getTopProducts(limit));
    }

    @GetMapping("/order-status")
    @AdminOnly
    public Result<List<OrderStatusVO>> orderStatus() {
        return Result.success(statisticsService.getOrderStatusDistribution());
    }

    @GetMapping("/user-registration-trend")
    @AdminOnly
    public Result<List<UserRegistrationTrendVO>> userRegistrationTrend(
            @RequestParam(defaultValue = "7") int days) {
        return Result.success(statisticsService.getUserRegistrationTrend(days));
    }
}
