package com.ecommerce.notification.util;

import com.ecommerce.order.service.OrderService;
import java.math.BigDecimal;

public final class NotificationHelper {
    private NotificationHelper() {}

    public static String getTitle(int newStatus) {
        return switch (newStatus) {
            case OrderService.STATUS_PENDING_PAY -> "订单创建成功，请尽快支付";
            case OrderService.STATUS_PAID -> "支付成功";
            case OrderService.STATUS_SHIPPED -> "订单已发货";
            case OrderService.STATUS_COMPLETED -> "订单已完成";
            case OrderService.STATUS_CANCELLED -> "订单已取消";
            case OrderService.STATUS_REFUNDING -> "退款申请已提交";
            case OrderService.STATUS_REFUNDED -> "退款成功";
            default -> "订单状态更新";
        };
    }

    public static String getContent(int newStatus, String orderNo, BigDecimal totalAmount) {
        return switch (newStatus) {
            case OrderService.STATUS_PENDING_PAY ->
                    String.format("您的订单 %s 已创建，金额 %.2f 元，请在15分钟内完成支付。", orderNo, totalAmount);
            case OrderService.STATUS_PAID ->
                    String.format("您的订单 %s 已支付成功，金额 %.2f 元，我们将尽快为您发货。", orderNo, totalAmount);
            case OrderService.STATUS_SHIPPED ->
                    String.format("您的订单 %s 已发货，请注意查收。", orderNo);
            case OrderService.STATUS_COMPLETED ->
                    String.format("您的订单 %s 已完成，感谢您的购买！如有任何问题请联系客服。", orderNo);
            case OrderService.STATUS_CANCELLED ->
                    String.format("您的订单 %s 已取消。如非本人操作，请联系客服。", orderNo);
            case OrderService.STATUS_REFUNDING ->
                    String.format("您的订单 %s 退款申请已提交，请耐心等待处理。", orderNo);
            case OrderService.STATUS_REFUNDED ->
                    String.format("您的订单 %s 退款 %.2f 元已成功，请查收。", orderNo, totalAmount);
            default ->
                    String.format("您的订单 %s 状态已更新。", orderNo);
        };
    }

    public static String getPaymentTimeoutContent(String orderNo) {
        return String.format("您的订单 %s 因超时未支付已自动取消，如需重新下单请前往商城。", orderNo);
    }
}
