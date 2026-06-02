package com.ecommerce.admin.dto;

import lombok.Data;
import java.math.BigDecimal;

@Data
public class DashboardOverviewVO {
    private Long totalUsers;
    private Long totalOrders;
    private BigDecimal totalSales;
    private Long todayOrders;
    private BigDecimal todaySales;
}
