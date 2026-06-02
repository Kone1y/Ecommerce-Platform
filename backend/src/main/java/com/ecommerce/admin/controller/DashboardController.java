package com.ecommerce.admin.controller;

import com.ecommerce.admin.dto.*;
import com.ecommerce.admin.service.StatisticsService;
import com.ecommerce.common.annotation.AdminOnly;
import com.ecommerce.common.result.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/dashboard")
@RequiredArgsConstructor
@Tag(name = "数据仪表盘", description = "经营数据概览、销售趋势、热销商品等统计")
@SecurityRequirement(name = "Bearer")
public class DashboardController {

    private final StatisticsService statisticsService;

    @GetMapping("/overview")
    @Operation(summary = "获取概览数据", description = "获取订单总数、销售总额、用户总数等概览统计")
    @AdminOnly
    public Result<DashboardOverviewVO> overview() {
        return Result.success(statisticsService.getOverview());
    }

    @GetMapping("/sales-trend")
    @Operation(summary = "获取销售趋势", description = "按天统计近期销售趋势数据")
    @AdminOnly
    public Result<List<SalesTrendVO>> salesTrend(
            @RequestParam(defaultValue = "7") int days) {
        return Result.success(statisticsService.getSalesTrend(days));
    }

    @GetMapping("/top-products")
    @Operation(summary = "获取热销商品", description = "查询销量最高的商品排行榜")
    @AdminOnly
    public Result<List<TopProductVO>> topProducts(
            @RequestParam(defaultValue = "10") int limit) {
        return Result.success(statisticsService.getTopProducts(limit));
    }

    @GetMapping("/order-status")
    @Operation(summary = "获取订单状态分布", description = "统计各状态订单的数量分布")
    @AdminOnly
    public Result<List<OrderStatusVO>> orderStatus() {
        return Result.success(statisticsService.getOrderStatusDistribution());
    }

    @GetMapping("/user-registration-trend")
    @Operation(summary = "获取用户注册趋势", description = "按天统计近期用户注册趋势数据")
    @AdminOnly
    public Result<List<UserRegistrationTrendVO>> userRegistrationTrend(
            @RequestParam(defaultValue = "7") int days) {
        return Result.success(statisticsService.getUserRegistrationTrend(days));
    }
}
