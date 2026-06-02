package com.ecommerce.admin.dto;

import lombok.Data;

@Data
public class OrderStatusVO {
    private Integer status;
    private String statusName;
    private Long count;
}
