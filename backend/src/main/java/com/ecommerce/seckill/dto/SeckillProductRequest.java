package com.ecommerce.seckill.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class SeckillProductRequest {
    @NotNull(message = "商品ID不能为空")
    private Long productId;
    @NotNull(message = "SKU ID不能为空")
    private Long skuId;
    @NotNull(message = "秒杀价格不能为空")
    private BigDecimal seckillPrice;
    @NotNull(message = "库存不能为空")
    private Integer totalStock;
    @NotNull(message = "开始时间不能为空")
    private LocalDateTime startTime;
    @NotNull(message = "结束时间不能为空")
    private LocalDateTime endTime;
}
