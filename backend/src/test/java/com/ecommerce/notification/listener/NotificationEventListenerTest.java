package com.ecommerce.notification.listener;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ecommerce.notification.entity.Notification;
import com.ecommerce.notification.event.OrderEvent;
import com.ecommerce.notification.mapper.NotificationMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class NotificationEventListenerTest {

    @Autowired
    private ApplicationEventPublisher eventPublisher;

    @Autowired
    private NotificationMapper notificationMapper;

    private static final Long TEST_USER_ID = 88888L;

    @AfterEach
    void cleanup() {
        notificationMapper.delete(
                new LambdaQueryWrapper<Notification>()
                        .eq(Notification::getUserId, TEST_USER_ID)
        );
    }

    @Test
    void testOrderCreatedEvent() throws InterruptedException {
        OrderEvent event = new OrderEvent(
                1L, "20260601000001", TEST_USER_ID,
                -1, 0, new BigDecimal("99.00")
        );
        eventPublisher.publishEvent(event);
        Thread.sleep(2000);

        Long count = notificationMapper.selectCount(
                new LambdaQueryWrapper<Notification>()
                        .eq(Notification::getUserId, TEST_USER_ID)
                        .eq(Notification::getType, "ORDER")
        );
        assertTrue(count > 0);

        Notification notification = notificationMapper.selectOne(
                new LambdaQueryWrapper<Notification>()
                        .eq(Notification::getUserId, TEST_USER_ID)
                        .eq(Notification::getType, "ORDER")
                        .last("LIMIT 1")
        );
        assertNotNull(notification);
        assertTrue(notification.getTitle().contains("创建成功"));
        assertTrue(notification.getContent().contains("20260601000001"));
    }

    @Test
    void testOrderPaidEvent() throws InterruptedException {
        OrderEvent event = new OrderEvent(
                2L, "20260601000002", TEST_USER_ID,
                0, 1, new BigDecimal("199.50")
        );
        eventPublisher.publishEvent(event);
        Thread.sleep(2000);

        Notification notification = notificationMapper.selectOne(
                new LambdaQueryWrapper<Notification>()
                        .eq(Notification::getUserId, TEST_USER_ID)
                        .eq(Notification::getType, "ORDER")
                        .last("LIMIT 1")
        );
        assertNotNull(notification);
        assertTrue(notification.getTitle().contains("支付成功"));
    }

    @Test
    void testOrderShippedEvent() throws InterruptedException {
        OrderEvent event = new OrderEvent(
                3L, "20260601000003", TEST_USER_ID,
                1, 3, new BigDecimal("50.00")
        );
        eventPublisher.publishEvent(event);
        Thread.sleep(2000);

        Notification notification = notificationMapper.selectOne(
                new LambdaQueryWrapper<Notification>()
                        .eq(Notification::getUserId, TEST_USER_ID)
                        .eq(Notification::getType, "ORDER")
                        .last("LIMIT 1")
        );
        assertNotNull(notification);
        assertTrue(notification.getTitle().contains("已发货"));
    }
}
