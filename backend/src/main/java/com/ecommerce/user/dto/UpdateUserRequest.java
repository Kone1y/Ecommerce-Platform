package com.ecommerce.user.dto;

import lombok.Data;

@Data
public class UpdateUserRequest {
    private String nickname;
    private String email;
    private String phone;
    private String avatar;
}
