package com.ecommerce.seckill.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ecommerce.common.result.Result;
import com.ecommerce.security.SecurityUserDetails;
import com.ecommerce.seckill.dto.SeckillResultVO;
import com.ecommerce.seckill.entity.SeckillOrder;
import com.ecommerce.seckill.entity.SeckillProduct;
import com.ecommerce.seckill.mapper.SeckillOrderMapper;
import com.ecommerce.seckill.service.SeckillProductService;
import com.ecommerce.seckill.service.SeckillService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/seckill")
@RequiredArgsConstructor
@Tag(name = "秒杀接口", description = "秒杀商品查询、秒杀下单、秒杀结果查询")
public class SeckillController {

    private final SeckillService seckillService;
    private final SeckillProductService seckillProductService;
    private final SeckillOrderMapper seckillOrderMapper;

    @GetMapping("/list")
    @Operation(summary = "获取秒杀商品列表", description = "查询当前可用的秒杀活动商品列表")
    public Result<List<Map<String, Object>>> listActiveSeckillProducts() {
        List<SeckillProduct> products = seckillProductService.listActive();

        List<Map<String, Object>> result = products.stream().map(p -> {
            Map<String, Object> map = new HashMap<>();
            map.put("id", p.getId());
            map.put("productId", p.getProductId());
            map.put("skuId", p.getSkuId());
            map.put("seckillPrice", p.getSeckillPrice());
            map.put("totalStock", p.getTotalStock());
            map.put("availableStock", p.getAvailableStock());
            map.put("startTime", p.getStartTime());
            map.put("endTime", p.getEndTime());
            map.put("status", p.getStatus());
            return map;
        }).collect(Collectors.toList());

        return Result.success(result);
    }

    @PostMapping("/{seckillProductId}")
    @Operation(summary = "执行秒杀", description = "用户参与指定秒杀商品的抢购")
    @SecurityRequirement(name = "Bearer")
    public Result<String> doSeckill(
            @AuthenticationPrincipal SecurityUserDetails userDetails,
            @PathVariable Long seckillProductId) {
        String message = seckillService.doSeckill(userDetails.getUserId(), seckillProductId);
        return Result.success(message);
    }

    @GetMapping("/result/{seckillProductId}")
    @Operation(summary = "查询秒杀结果", description = "查询当前用户对指定秒杀商品的抢购结果")
    @SecurityRequirement(name = "Bearer")
    public Result<SeckillResultVO> getSeckillResult(
            @AuthenticationPrincipal SecurityUserDetails userDetails,
            @PathVariable Long seckillProductId) {
        Long userId = userDetails.getUserId();

        SeckillOrder seckillOrder = seckillOrderMapper.selectOne(
                new LambdaQueryWrapper<SeckillOrder>()
                        .eq(SeckillOrder::getUserId, userId)
                        .eq(SeckillOrder::getSeckillProductId, seckillProductId)
        );

        if (seckillOrder == null) {
            return Result.success(null);
        }

        SeckillResultVO vo;
        switch (seckillOrder.getStatus()) {
            case 0:
                vo = SeckillResultVO.pending(seckillOrder.getId());
                break;
            case 1:
                vo = SeckillResultVO.success(seckillOrder.getId(), seckillOrder.getOrderId());
                break;
            case 2:
                vo = SeckillResultVO.failed(seckillOrder.getId());
                break;
            default:
                vo = SeckillResultVO.failed(seckillOrder.getId());
        }

        return Result.success(vo);
    }
}
