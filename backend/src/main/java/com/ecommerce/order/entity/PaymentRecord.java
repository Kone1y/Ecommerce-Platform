package com.ecommerce.order.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.ecommerce.common.handler.JsonTypeHandler;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName(value = "payment_record", autoResultMap = true)
public class PaymentRecord {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long orderId;

    private String paymentNo;

    /** ALIPAY / WX_PAY / MOCK */
    private String paymentMethod;

    private BigDecimal amount;

    /** 0-待支付 1-成功 2-失败 */
    private Integer status;

    private LocalDateTime payTime;

    @TableField(typeHandler = JsonTypeHandler.class)
    private Object callbackData;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
