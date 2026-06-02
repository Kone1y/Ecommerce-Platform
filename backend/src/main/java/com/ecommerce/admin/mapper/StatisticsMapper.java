package com.ecommerce.admin.mapper;

import com.ecommerce.admin.dto.OrderStatusVO;
import com.ecommerce.admin.dto.SalesTrendVO;
import com.ecommerce.admin.dto.TopProductVO;
import com.ecommerce.admin.dto.UserRegistrationTrendVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Mapper
public interface StatisticsMapper {

    @Select("SELECT COUNT(*) FROM user")
    Long countTotalUsers();

    @Select("SELECT COUNT(*) FROM orders")
    Long countTotalOrders();

    @Select("SELECT IFNULL(SUM(total_amount), 0) FROM orders WHERE status IN (1, 2, 3, 4)")
    BigDecimal sumTotalSales();

    @Select("SELECT COUNT(*) FROM orders WHERE DATE(create_time) = CURDATE()")
    Long countTodayOrders();

    @Select("SELECT IFNULL(SUM(total_amount), 0) FROM orders WHERE status IN (1, 2, 3, 4) AND DATE(create_time) = CURDATE()")
    BigDecimal sumTodaySales();

    @Select("SELECT DATE(create_time) AS date, " +
            "COUNT(*) AS order_count, " +
            "IFNULL(SUM(total_amount), 0) AS sales_amount " +
            "FROM orders " +
            "WHERE status IN (1, 2, 3, 4) AND create_time >= #{startDate} " +
            "GROUP BY DATE(create_time) " +
            "ORDER BY date ASC")
    List<SalesTrendVO> selectSalesTrend(@Param("startDate") LocalDate startDate);

    @Select("SELECT oi.product_id, p.name AS product_name, p.main_image AS main_image, " +
            "SUM(oi.quantity) AS total_quantity, SUM(oi.quantity * oi.unit_price) AS total_amount " +
            "FROM order_item oi " +
            "INNER JOIN product p ON oi.product_id = p.id " +
            "INNER JOIN orders o ON oi.order_id = o.id " +
            "WHERE o.status IN (1, 2, 3, 4) " +
            "GROUP BY oi.product_id, p.name, p.main_image " +
            "ORDER BY total_quantity DESC " +
            "LIMIT #{limit}")
    List<TopProductVO> selectTopProducts(@Param("limit") int limit);

    @Select("SELECT status, COUNT(*) AS count FROM orders GROUP BY status ORDER BY status")
    List<OrderStatusVO> selectOrderStatusDistribution();

    @Select("SELECT DATE(create_time) AS date, COUNT(*) AS count " +
            "FROM user " +
            "WHERE create_time >= #{startDate} " +
            "GROUP BY DATE(create_time) " +
            "ORDER BY date ASC")
    List<UserRegistrationTrendVO> selectUserRegistrationTrend(@Param("startDate") LocalDate startDate);
}
