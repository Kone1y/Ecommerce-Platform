package com.ecommerce.notification.event;

import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import java.math.BigDecimal;

@Component
@RequiredArgsConstructor
public class OrderEventPublisher {
    private final ApplicationEventPublisher eventPublisher;

    public void publishOrderStatusChanged(Long orderId, String orderNo, Long userId,
                                          int oldStatus, int newStatus, BigDecimal totalAmount) {
        eventPublisher.publishEvent(new OrderEvent(orderId, orderNo, userId, oldStatus, newStatus, totalAmount));
    }
}
