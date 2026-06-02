package com.ecommerce.admin.dto;

import lombok.Data;

@Data
public class AdminProductQueryRequest {
    private String name;
    private Long categoryId;
    private Integer status;
    private Integer pageNum = 1;
    private Integer pageSize = 10;
}
