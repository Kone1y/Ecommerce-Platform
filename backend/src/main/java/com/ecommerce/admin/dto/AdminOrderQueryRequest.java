package com.ecommerce.admin.dto;

import lombok.Data;

@Data
public class AdminOrderQueryRequest {
    private String orderNo;
    private Long userId;
    private Integer status;
    private Integer pageNum = 1;
    private Integer pageSize = 10;
}
