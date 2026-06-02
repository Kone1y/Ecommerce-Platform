package com.ecommerce.seckill.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SeckillOrderDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long userId;
    private Long seckillProductId;
    private Long skuId;
    private LocalDateTime sendTime;
    private String messageId;
}
