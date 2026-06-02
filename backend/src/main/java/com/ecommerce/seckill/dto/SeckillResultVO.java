package com.ecommerce.seckill.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SeckillResultVO {

    private Long seckillOrderId;
    private Long orderId;
    private Integer status;
    private String statusDesc;

    public static SeckillResultVO pending(Long seckillOrderId) {
        SeckillResultVO vo = new SeckillResultVO();
        vo.setSeckillOrderId(seckillOrderId);
        vo.setStatus(0);
        vo.setStatusDesc("排队中");
        return vo;
    }

    public static SeckillResultVO success(Long seckillOrderId, Long orderId) {
        SeckillResultVO vo = new SeckillResultVO();
        vo.setSeckillOrderId(seckillOrderId);
        vo.setOrderId(orderId);
        vo.setStatus(1);
        vo.setStatusDesc("下单成功");
        return vo;
    }

    public static SeckillResultVO failed(Long seckillOrderId) {
        SeckillResultVO vo = new SeckillResultVO();
        vo.setSeckillOrderId(seckillOrderId);
        vo.setStatus(2);
        vo.setStatusDesc("下单失败");
        return vo;
    }
}
