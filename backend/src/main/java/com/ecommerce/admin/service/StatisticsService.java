package com.ecommerce.admin.service;

import com.ecommerce.admin.dto.*;
import com.ecommerce.admin.mapper.StatisticsMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class StatisticsService {

    private final StatisticsMapper statisticsMapper;

    public DashboardOverviewVO getOverview() {
        DashboardOverviewVO vo = new DashboardOverviewVO();
        vo.setTotalUsers(statisticsMapper.countTotalUsers());
        vo.setTotalOrders(statisticsMapper.countTotalOrders());
        vo.setTotalSales(statisticsMapper.sumTotalSales());
        vo.setTodayOrders(statisticsMapper.countTodayOrders());
        vo.setTodaySales(statisticsMapper.sumTodaySales());
        return vo;
    }

    public List<SalesTrendVO> getSalesTrend(int days) {
        if (days != 7 && days != 30) {
            days = 7;
        }
        LocalDate startDate = LocalDate.now().minusDays(days - 1);
        List<SalesTrendVO> dbResult = statisticsMapper.selectSalesTrend(startDate);
        return fillMissingDates(dbResult, startDate, days);
    }

    public List<TopProductVO> getTopProducts(int limit) {
        if (limit <= 0 || limit > 50) {
            limit = 10;
        }
        return statisticsMapper.selectTopProducts(limit);
    }

    public List<OrderStatusVO> getOrderStatusDistribution() {
        List<OrderStatusVO> list = statisticsMapper.selectOrderStatusDistribution();
        list.forEach(vo -> vo.setStatusName(getStatusName(vo.getStatus())));
        return list;
    }

    public List<UserRegistrationTrendVO> getUserRegistrationTrend(int days) {
        if (days != 7 && days != 30) {
            days = 7;
        }
        LocalDate startDate = LocalDate.now().minusDays(days - 1);
        List<UserRegistrationTrendVO> dbResult = statisticsMapper.selectUserRegistrationTrend(startDate);
        return fillMissingUserDates(dbResult, startDate, days);
    }

    private List<SalesTrendVO> fillMissingDates(List<SalesTrendVO> dbResult, LocalDate startDate, int days) {
        List<SalesTrendVO> result = new ArrayList<>();
        Map<LocalDate, SalesTrendVO> dateMap = new HashMap<>();
        for (SalesTrendVO vo : dbResult) {
            dateMap.put(vo.getDate(), vo);
        }
        for (int i = 0; i < days; i++) {
            LocalDate date = startDate.plusDays(i);
            SalesTrendVO vo = dateMap.get(date);
            if (vo == null) {
                vo = new SalesTrendVO();
                vo.setDate(date);
                vo.setOrderCount(0L);
                vo.setSalesAmount(java.math.BigDecimal.ZERO);
            }
            result.add(vo);
        }
        return result;
    }

    private List<UserRegistrationTrendVO> fillMissingUserDates(
            List<UserRegistrationTrendVO> dbResult, LocalDate startDate, int days) {
        List<UserRegistrationTrendVO> result = new ArrayList<>();
        Map<LocalDate, UserRegistrationTrendVO> dateMap = new HashMap<>();
        for (UserRegistrationTrendVO vo : dbResult) {
            dateMap.put(vo.getDate(), vo);
        }
        for (int i = 0; i < days; i++) {
            LocalDate date = startDate.plusDays(i);
            UserRegistrationTrendVO vo = dateMap.get(date);
            if (vo == null) {
                vo = new UserRegistrationTrendVO();
                vo.setDate(date);
                vo.setCount(0L);
            }
            result.add(vo);
        }
        return result;
    }

    private String getStatusName(Integer status) {
        if (status == null) return "未知";
        return switch (status) {
            case 0 -> "待支付";
            case 1 -> "已支付";
            case 2 -> "待发货";
            case 3 -> "已发货";
            case 4 -> "已完成";
            case 5 -> "已取消";
            case 6 -> "退款中";
            case 7 -> "已退款";
            default -> "未知";
        };
    }
}
