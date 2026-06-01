package com.ecommerce.product.dto;

import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class ProductDetailResponse {
    private Long id;
    private String name;
    private String description;
    private Long categoryId;
    private String categoryName;
    private String mainImage;
    private List<String> images;
    private BigDecimal price;
    private Integer status;
    private Integer saleCount;
    private LocalDateTime createTime;
    private List<SkuItem> skuList;
}
