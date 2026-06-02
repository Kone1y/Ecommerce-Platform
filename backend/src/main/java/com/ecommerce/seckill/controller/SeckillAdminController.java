package com.ecommerce.seckill.controller;

import com.ecommerce.common.annotation.AdminOnly;
import com.ecommerce.common.result.Result;
import com.ecommerce.seckill.dto.SeckillProductRequest;
import com.ecommerce.seckill.entity.SeckillProduct;
import com.ecommerce.seckill.service.SeckillProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/seckill")
@RequiredArgsConstructor
@Tag(name = "秒杀管理接口（管理员）", description = "秒杀商品的创建、修改、状态管理")
@SecurityRequirement(name = "Bearer")
public class SeckillAdminController {

    private final SeckillProductService seckillProductService;

    @GetMapping
    @Operation(summary = "获取秒杀商品列表", description = "管理员查询所有秒杀商品")
    @AdminOnly
    public Result<List<SeckillProduct>> list() {
        return Result.success(seckillProductService.listAll());
    }

    @GetMapping("/{id}")
    @Operation(summary = "获取秒杀商品详情", description = "管理员查看指定秒杀商品详情")
    @AdminOnly
    public Result<SeckillProduct> getById(@PathVariable Long id) {
        return Result.success(seckillProductService.getById(id));
    }

    @PostMapping
    @Operation(summary = "创建秒杀商品", description = "管理员创建新的秒杀活动商品")
    @AdminOnly
    public Result<Long> create(@Valid @RequestBody SeckillProductRequest request) {
        Long id = seckillProductService.create(request);
        return Result.success(id);
    }

    @PutMapping("/{id}")
    @Operation(summary = "更新秒杀商品", description = "管理员修改秒杀商品信息")
    @AdminOnly
    public Result<Void> update(@PathVariable Long id,
                               @Valid @RequestBody SeckillProductRequest request) {
        seckillProductService.update(id, request);
        return Result.success();
    }

    @PutMapping("/{id}/status")
    @Operation(summary = "更新秒杀商品状态", description = "管理员设置秒杀商品状态：未开始、进行中或已结束")
    @AdminOnly
    public Result<Void> updateStatus(@PathVariable Long id,
                                     @RequestBody Map<String, Integer> body) {
        Integer status = body.get("status");
        if (status == null || (status != 0 && status != 1 && status != 2)) {
            return Result.error(400, "status 只能为 0（未开始）、1（进行中）或 2（已结束）");
        }
        seckillProductService.updateStatus(id, status);
        return Result.success();
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "删除秒杀商品", description = "管理员删除指定秒杀商品")
    @AdminOnly
    public Result<Void> delete(@PathVariable Long id) {
        seckillProductService.delete(id);
        return Result.success();
    }
}
