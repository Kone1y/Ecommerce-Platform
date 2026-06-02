package com.ecommerce.notification.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ecommerce.notification.entity.Notification;
import com.ecommerce.notification.mapper.NotificationMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class NotificationServiceTest {

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private NotificationMapper notificationMapper;

    private static final Long TEST_USER_ID = 99999L;

    @AfterEach
    void cleanup() {
        notificationMapper.delete(
                new LambdaQueryWrapper<Notification>()
                        .eq(Notification::getUserId, TEST_USER_ID)
        );
    }

    @Test
    void testSendNotification() {
        Notification notification = notificationService.send(
                TEST_USER_ID, "测试标题", "测试内容", "ORDER"
        );
        assertNotNull(notification.getId());
        assertEquals(TEST_USER_ID, notification.getUserId());
        assertEquals("测试标题", notification.getTitle());
        assertEquals("ORDER", notification.getType());
        assertEquals(0, notification.getIsRead());
    }

    @Test
    void testListNotifications() {
        notificationService.send(TEST_USER_ID, "标题1", "内容1", "ORDER");
        notificationService.send(TEST_USER_ID, "标题2", "内容2", "SYSTEM");
        notificationService.send(TEST_USER_ID, "标题3", "内容3", "PROMOTION");

        var page = notificationService.listNotifications(TEST_USER_ID, 1, 10);
        assertEquals(3, page.getTotal());
        assertEquals(3, page.getRecords().size());
        // Verify all titles are present (order by createTime DESC may be non-deterministic within same second)
        var titles = page.getRecords().stream().map(n -> n.getTitle()).toList();
        assertTrue(titles.contains("标题1"));
        assertTrue(titles.contains("标题2"));
        assertTrue(titles.contains("标题3"));
    }

    @Test
    void testMarkRead() {
        Notification notification = notificationService.send(
                TEST_USER_ID, "未读通知", "请阅读", "SYSTEM"
        );
        notificationService.markRead(TEST_USER_ID, notification.getId());
        Notification updated = notificationMapper.selectById(notification.getId());
        assertEquals(1, updated.getIsRead());
    }

    @Test
    void testMarkReadNotFound() {
        assertThrows(com.ecommerce.common.exception.BizException.class,
                () -> notificationService.markRead(TEST_USER_ID, 123456L));
    }

    @Test
    void testMarkAllRead() {
        notificationService.send(TEST_USER_ID, "通知1", "内容1", "ORDER");
        notificationService.send(TEST_USER_ID, "通知2", "内容2", "ORDER");
        notificationService.markAllRead(TEST_USER_ID);

        Long unreadCount = notificationMapper.selectCount(
                new LambdaQueryWrapper<Notification>()
                        .eq(Notification::getUserId, TEST_USER_ID)
                        .eq(Notification::getIsRead, 0)
        );
        assertEquals(0L, unreadCount);
    }

    @Test
    void testGetUnreadCount() {
        notificationService.send(TEST_USER_ID, "通知1", "内容1", "ORDER");
        notificationService.send(TEST_USER_ID, "通知2", "内容2", "ORDER");

        var countVO = notificationService.getUnreadCount(TEST_USER_ID);
        assertEquals(2L, countVO.getCount());

        notificationService.markAllRead(TEST_USER_ID);

        var countVOAfter = notificationService.getUnreadCount(TEST_USER_ID);
        assertEquals(0L, countVOAfter.getCount());
    }

    @Test
    void testMarkReadIdempotent() {
        Notification notification = notificationService.send(
                TEST_USER_ID, "已读通知", "不要重复标记", "SYSTEM"
        );
        notificationService.markRead(TEST_USER_ID, notification.getId());
        assertDoesNotThrow(() -> notificationService.markRead(TEST_USER_ID, notification.getId()));
        Notification updated = notificationMapper.selectById(notification.getId());
        assertEquals(1, updated.getIsRead());
    }
}
