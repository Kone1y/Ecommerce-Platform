package com.ecommerce.order.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class OrderDetailVO {

    private Long id;
    private String orderNo;
    private BigDecimal totalAmount;
    private Integer status;
    private String statusText;
    private String payMethod;
    private LocalDateTime payTime;
    private LocalDateTime shippingTime;
    private LocalDateTime finishTime;
    private Object addressSnapshot;
    private String remark;
    private LocalDateTime createTime;

    private List<OrderItemVO> orderItems;

    @Data
    public static class OrderItemVO {
        private Long id;
        private Long productId;
        private Long skuId;
        private String productName;
        private String productImage;
        private String skuName;
        private Integer quantity;
        private BigDecimal unitPrice;
        private BigDecimal totalPrice;
    }
}
