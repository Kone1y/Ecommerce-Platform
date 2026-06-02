package com.ecommerce.admin.dto;

import lombok.Data;
import java.math.BigDecimal;

@Data
public class TopProductVO {
    private Long productId;
    private String productName;
    private String mainImage;
    private Long totalQuantity;
    private BigDecimal totalAmount;
}
