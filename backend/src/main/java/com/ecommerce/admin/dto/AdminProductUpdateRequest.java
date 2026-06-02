package com.ecommerce.admin.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
public class AdminProductUpdateRequest {
    private String name;
    private Long categoryId;
    private String mainImage;
    private List<String> images;
    private String description;
    private BigDecimal price;
    private Integer status;
    /** SKU 列表（传入则全量更新） */
    private List<AdminProductRequest.SkuDTO> skuList;
}
