package com.ecommerce.admin.dto;

import lombok.Data;

@Data
public class AdminUserQueryRequest {
    private String username;
    private String phone;
    private Integer status;
    private String role;
    private Integer pageNum = 1;
    private Integer pageSize = 10;
}
