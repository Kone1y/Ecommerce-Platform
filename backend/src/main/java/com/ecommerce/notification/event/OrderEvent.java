package com.ecommerce.notification.event;

import lombok.Getter;
import java.math.BigDecimal;

@Getter
public class OrderEvent {
    private final Long orderId;
    private final String orderNo;
    private final Long userId;
    private final int oldStatus;
    private final int newStatus;
    private final BigDecimal totalAmount;

    public OrderEvent(Long orderId, String orderNo, Long userId,
                      int oldStatus, int newStatus, BigDecimal totalAmount) {
        this.orderId = orderId;
        this.orderNo = orderNo;
        this.userId = userId;
        this.oldStatus = oldStatus;
        this.newStatus = newStatus;
        this.totalAmount = totalAmount;
    }
}
