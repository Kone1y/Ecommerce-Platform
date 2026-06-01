package com.ecommerce.product.dto;

import lombok.Data;
import java.math.BigDecimal;

@Data
public class ProductListRequest {
    private String keyword;
    private Long categoryId;
    private BigDecimal minPrice;
    private BigDecimal maxPrice;
    private Integer pageNum = 1;
    private Integer pageSize = 10;
    private String sortField = "createTime";
    private String sortDirection = "desc";
}
