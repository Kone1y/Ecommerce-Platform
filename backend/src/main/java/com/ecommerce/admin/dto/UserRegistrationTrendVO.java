package com.ecommerce.admin.dto;

import lombok.Data;
import java.time.LocalDate;

@Data
public class UserRegistrationTrendVO {
    private LocalDate date;
    private Long count;
}
