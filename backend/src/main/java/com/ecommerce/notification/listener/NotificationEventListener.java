package com.ecommerce.notification.listener;

import com.ecommerce.notification.event.OrderEvent;
import com.ecommerce.notification.service.NotificationService;
import com.ecommerce.notification.util.NotificationHelper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationEventListener {

    private final NotificationService notificationService;

    @Async
    @EventListener
    public void onOrderStatusChanged(OrderEvent event) {
        try {
            String title = NotificationHelper.getTitle(event.getNewStatus());
            String content = NotificationHelper.getContent(event.getNewStatus(), event.getOrderNo(), event.getTotalAmount());
            notificationService.send(event.getUserId(), title, content, "ORDER");
            log.info("订单通知已发送: orderId={}, userId={}, status={}", event.getOrderId(), event.getUserId(), event.getNewStatus());
        } catch (Exception e) {
            log.error("发送订单通知失败: orderId={}", event.getOrderId(), e);
        }
    }
}
