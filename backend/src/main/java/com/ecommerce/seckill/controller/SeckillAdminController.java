package com.ecommerce.seckill.controller;

import com.ecommerce.common.annotation.AdminOnly;
import com.ecommerce.common.result.Result;
import com.ecommerce.seckill.dto.SeckillProductRequest;
import com.ecommerce.seckill.entity.SeckillProduct;
import com.ecommerce.seckill.service.SeckillProductService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/seckill")
@RequiredArgsConstructor
public class SeckillAdminController {

    private final SeckillProductService seckillProductService;

    @GetMapping
    @AdminOnly
    public Result<List<SeckillProduct>> list() {
        return Result.success(seckillProductService.listAll());
    }

    @GetMapping("/{id}")
    @AdminOnly
    public Result<SeckillProduct> getById(@PathVariable Long id) {
        return Result.success(seckillProductService.getById(id));
    }

    @PostMapping
    @AdminOnly
    public Result<Long> create(@Valid @RequestBody SeckillProductRequest request) {
        Long id = seckillProductService.create(request);
        return Result.success(id);
    }

    @PutMapping("/{id}")
    @AdminOnly
    public Result<Void> update(@PathVariable Long id,
                               @Valid @RequestBody SeckillProductRequest request) {
        seckillProductService.update(id, request);
        return Result.success();
    }

    @PutMapping("/{id}/status")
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
    @AdminOnly
    public Result<Void> delete(@PathVariable Long id) {
        seckillProductService.delete(id);
        return Result.success();
    }
}
