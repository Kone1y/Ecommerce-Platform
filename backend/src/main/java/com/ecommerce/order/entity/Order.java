package com.ecommerce.order.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.ecommerce.common.handler.JsonTypeHandler;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName(value = "orders", autoResultMap = true)
public class Order {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String orderNo;

    private Long userId;

    private BigDecimal totalAmount;

    /** 0-待支付 1-已支付 2-待发货 3-已发货 4-已完成 5-已取消 6-退款中 7-已退款 */
    private Integer status;

    private String payMethod;

    private LocalDateTime payTime;

    private LocalDateTime shippingTime;

    private LocalDateTime finishTime;

    @TableField(typeHandler = JsonTypeHandler.class)
    private Object addressSnapshot;

    private String remark;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
