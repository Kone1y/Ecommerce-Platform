package com.ecommerce.order.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class PaymentRequest {

    @NotNull(message = "订单ID不能为空")
    private Long orderId;

    /** 支付方式: ALIPAY / WX_PAY / MOCK */
    @NotNull(message = "支付方式不能为空")
    private String paymentMethod;
}
