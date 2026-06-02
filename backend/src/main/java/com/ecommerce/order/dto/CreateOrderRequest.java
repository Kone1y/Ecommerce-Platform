package com.ecommerce.order.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

@Data
public class CreateOrderRequest {

    @NotNull(message = "购物车项不能为空")
    private List<Long> cartItemIds;

    @NotNull(message = "收货地址不能为空")
    private Long addressId;

    private String remark;
}
