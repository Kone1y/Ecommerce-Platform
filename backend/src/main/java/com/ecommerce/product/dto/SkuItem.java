package com.ecommerce.product.dto;

import lombok.Data;
import java.math.BigDecimal;

@Data
public class SkuItem {
    private Long id;
    private String skuName;
    private BigDecimal price;
    private Integer stock;
    private Object attributes;

    public SkuItem() {}

    public SkuItem(Long id, String skuName, BigDecimal price, Integer stock, Object attributes) {
        this.id = id;
        this.skuName = skuName;
        this.price = price;
        this.stock = stock;
        this.attributes = attributes;
    }
}
