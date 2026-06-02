package com.ecommerce.notification.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ecommerce.common.exception.BizException;
import com.ecommerce.notification.dto.NotificationVO;
import com.ecommerce.notification.dto.UnreadCountVO;
import com.ecommerce.notification.entity.Notification;
import com.ecommerce.notification.mapper.NotificationMapper;
import com.ecommerce.notification.websocket.NotificationWebSocketHandler;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationMapper notificationMapper;
    private final NotificationWebSocketHandler webSocketHandler;

    private static final Map<String, String> TYPE_TEXT_MAP = Map.of(
            "ORDER", "订单通知",
            "SYSTEM", "系统通知",
            "PROMOTION", "促销通知"
    );

    @Transactional
    public Notification send(Long userId, String title, String content, String type) {
        Notification notification = new Notification();
        notification.setUserId(userId);
        notification.setTitle(title);
        notification.setContent(content);
        notification.setType(type);
        notification.setIsRead(0);
        notificationMapper.insert(notification);
        pushToUser(userId, notification);
        log.info("发送通知: userId={}, title={}, type={}", userId, title, type);
        return notification;
    }

    @Transactional
    public void batchSend(List<Long> userIds, String title, String content, String type) {
        for (Long userId : userIds) {
            Notification notification = new Notification();
            notification.setUserId(userId);
            notification.setTitle(title);
            notification.setContent(content);
            notification.setType(type);
            notification.setIsRead(0);
            notificationMapper.insert(notification);
            pushToUser(userId, notification);
        }
        log.info("批量发送通知: userCount={}, title={}, type={}", userIds.size(), title, type);
    }

    public Page<NotificationVO> listNotifications(Long userId, int pageNum, int pageSize) {
        Page<Notification> page = notificationMapper.selectPage(
                new Page<>(pageNum, pageSize),
                new LambdaQueryWrapper<Notification>()
                        .eq(Notification::getUserId, userId)
                        .orderByDesc(Notification::getCreateTime)
        );
        Page<NotificationVO> voPage = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        List<NotificationVO> voList = page.getRecords().stream().map(this::toVO).collect(Collectors.toList());
        voPage.setRecords(voList);
        return voPage;
    }

    @Transactional
    public void markRead(Long userId, Long notificationId) {
        Notification notification = notificationMapper.selectById(notificationId);
        if (notification == null || !notification.getUserId().equals(userId)) {
            throw new BizException(404, "通知不存在");
        }
        if (notification.getIsRead() == 0) {
            notification.setIsRead(1);
            notificationMapper.updateById(notification);
        }
    }

    @Transactional
    public void markAllRead(Long userId) {
        notificationMapper.update(null,
                new LambdaUpdateWrapper<Notification>()
                        .eq(Notification::getUserId, userId)
                        .eq(Notification::getIsRead, 0)
                        .set(Notification::getIsRead, 1)
        );
    }

    public UnreadCountVO getUnreadCount(Long userId) {
        Long count = notificationMapper.selectCount(
                new LambdaQueryWrapper<Notification>()
                        .eq(Notification::getUserId, userId)
                        .eq(Notification::getIsRead, 0)
        );
        return new UnreadCountVO(count);
    }

    private NotificationVO toVO(Notification notification) {
        NotificationVO vo = new NotificationVO();
        vo.setId(notification.getId());
        vo.setTitle(notification.getTitle());
        vo.setContent(notification.getContent());
        vo.setType(notification.getType());
        vo.setTypeText(TYPE_TEXT_MAP.getOrDefault(notification.getType(), "未知"));
        vo.setIsRead(notification.getIsRead());
        vo.setCreateTime(notification.getCreateTime());
        return vo;
    }

    private void pushToUser(Long userId, Notification notification) {
        try {
            Map<String, Object> message = new HashMap<>();
            message.put("type", "NEW_NOTIFICATION");
            message.put("data", toVO(notification));
            webSocketHandler.sendToUser(userId, new ObjectMapper().writeValueAsString(message));
        } catch (Exception e) {
            log.warn("WebSocket推送通知失败: userId={}, error={}", userId, e.getMessage());
        }
    }
}
