package com.ecommerce.product.dto;

import lombok.Data;
import java.math.BigDecimal;
import java.util.List;

@Data
public class ProductUpdateRequest {
    private String name;
    private String description;
    private Long categoryId;
    private String mainImage;
    private List<String> images;
    private BigDecimal price;
    private Integer status;
    private List<ProductCreateRequest.SkuCreateItem> skuList;
}
