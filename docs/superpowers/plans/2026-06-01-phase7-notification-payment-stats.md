# Phase 7: 消息通知 + 支付完善 + 数据统计 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 实现站内通知系统（WebSocket 实时推送），完善支付超时自动取消机制，补充数据统计功能。

**Architecture:** 站内通知存储在 MySQL，通过 WebSocket 实时推送新通知到前端。支付超时使用 Spring @Scheduled 定时任务扫描未支付订单。通知在订单状态变更时通过 Spring ApplicationEvent 自动触发。

**Tech Stack:** Spring Boot 3.2, Spring WebSocket, MyBatis-Plus 3.5.5, Spring Security 6, Redis 7, Knife4j 4, Lombok, Maven

**Project Root:** `D:\AppCode\langchain\ecommerce-platform`
**Backend Root:** `D:/AppCode/langchain/ecommerce-platform/backend`
**Base Package:** `com.ecommerce`

---

## 文件结构总览

```
ecommerce-platform/
  sql/schema.sql                                       (modify: add notification table)
  backend/
    pom.xml                                            (modify: add spring-boot-starter-websocket)
    src/main/resources/application.yml                 (modify: add WebSocket config)
    src/main/java/com/ecommerce/
      Application.java                                 (modify: add @EnableScheduling)
      common/config/
        SecurityConfig.java                            (modify: allow WebSocket handshake)
        WebSocketConfig.java                            (new)
      notification/
        entity/Notification.java                       (new)
        mapper/NotificationMapper.java                 (new)
        dto/NotificationVO.java                        (new)
        dto/UnreadCountVO.java                         (new)
        service/NotificationService.java              (new)
        event/OrderEventPublisher.java                 (new)
        event/OrderEvent.java                          (new)
        listener/NotificationEventListener.java        (new)
        util/NotificationHelper.java                   (new)
        controller/NotificationController.java         (new)
        websocket/
          NotificationWebSocketHandler.java           (new)
          WebSocketSessionManager.java                 (new)
      order/
        task/PaymentTimeoutTask.java                   (new)
    src/test/java/com/ecommerce/notification/
      service/NotificationServiceTest.java             (new)
      listener/NotificationEventListenerTest.java      (new)
```

---

### Task 1: 数据库扩展 - 添加通知表 + Maven 依赖

**Files:**
- Modify: `ecommerce-platform/sql/schema.sql`
- Modify: `ecommerce-platform/backend/pom.xml`
- Modify: `ecommerce-platform/backend/src/main/resources/application.yml`

- [ ] **Step 1: 在 schema.sql 末尾添加通知表**

在 `sql/schema.sql` 文件末尾追加：

```sql
-- 站内通知表
CREATE TABLE IF NOT EXISTS `notification` (
    `id` BIGINT PRIMARY KEY AUTO_INCREMENT,
    `user_id` BIGINT NOT NULL,
    `title` VARCHAR(200) NOT NULL,
    `content` TEXT,
    `type` VARCHAR(20) NOT NULL COMMENT 'ORDER/SYSTEM/PROMOTION',
    `is_read` TINYINT DEFAULT 0 COMMENT '0-未读 1-已读',
    `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX `idx_user_read` (`user_id`, `is_read`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='站内通知表';
```

- [ ] **Step 2: 执行 SQL 建表**

```bash
docker exec -i ecommerce-mysql mysql -uroot -proot123456 ecommerce < D:/AppCode/langchain/ecommerce-platform/sql/schema.sql
```

- [ ] **Step 3: 验证建表**

```bash
docker exec ecommerce-mysql mysql -uroot -proot123456 -e "USE ecommerce; SHOW TABLES;"
```

Expected: 输出包含 `notification` 表。

- [ ] **Step 4: 添加 WebSocket Maven 依赖到 pom.xml**

在 `pom.xml` 的 `<dependencies>` 节点中，`<!-- Lombok -->` 之前添加 WebSocket 依赖：

```xml
        <!-- WebSocket -->
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-websocket</artifactId>
        </dependency>
```

- [ ] **Step 5: 添加 WebSocket 配置到 application.yml**

在 `application.yml` 文件末尾追加：

```yaml
websocket:
  allowed-origins: "*"
  ping-interval: 30000
```

- [ ] **Step 6: 验证编译**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn compile -q
```

Expected: 编译成功。

- [ ] **Step 7: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add sql/schema.sql backend/pom.xml backend/src/main/resources/application.yml
git commit -m "feat(phase7): add notification table, WebSocket dependency, and config"
```

---

### Task 2: 通知实体 + Mapper + DTO + Service

**Files:**
- Create: `backend/src/main/java/com/ecommerce/notification/entity/Notification.java`
- Create: `backend/src/main/java/com/ecommerce/notification/mapper/NotificationMapper.java`
- Create: `backend/src/main/java/com/ecommerce/notification/dto/NotificationVO.java`
- Create: `backend/src/main/java/com/ecommerce/notification/dto/UnreadCountVO.java`
- Create: `backend/src/main/java/com/ecommerce/notification/service/NotificationService.java`

- [ ] **Step 1: 创建 Notification.java**

```java
package com.ecommerce.notification.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("notification")
public class Notification {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private String title;

    private String content;

    /** ORDER / SYSTEM / PROMOTION */
    private String type;

    /** 0-未读 1-已读 */
    private Integer isRead;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
```

- [ ] **Step 2: 创建 NotificationMapper.java**

```java
package com.ecommerce.notification.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ecommerce.notification.entity.Notification;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface NotificationMapper extends BaseMapper<Notification> {
}
```

- [ ] **Step 3: 创建 NotificationVO.java**

```java
package com.ecommerce.notification.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class NotificationVO {

    private Long id;

    private String title;

    private String content;

    /** ORDER / SYSTEM / PROMOTION */
    private String type;

    /** 类型文本 */
    private String typeText;

    /** 0-未读 1-已读 */
    private Integer isRead;

    private LocalDateTime createTime;
}
```

- [ ] **Step 4: 创建 UnreadCountVO.java**

```java
package com.ecommerce.notification.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UnreadCountVO {

    /** 未读通知总数 */
    private Long count;
}
```

- [ ] **Step 5: 创建 NotificationService.java**

```java
package com.ecommerce.notification.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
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

    /**
     * 发送通知并推送到 WebSocket
     */
    @Transactional
    public Notification send(Long userId, String title, String content, String type) {
        Notification notification = new Notification();
        notification.setUserId(userId);
        notification.setTitle(title);
        notification.setContent(content);
        notification.setType(type);
        notification.setIsRead(0);

        notificationMapper.insert(notification);

        // 推送到 WebSocket
        pushToUser(userId, notification);

        log.info("发送通知: userId={}, title={}, type={}", userId, title, type);
        return notification;
    }

    /**
     * 批量发送通知（如系统公告）
     */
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

    /**
     * 分页查询通知列表
     */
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

    /**
     * 标记单条通知已读
     */
    @Transactional
    public void markRead(Long userId, Long notificationId) {
        Notification notification = notificationMapper.selectById(notificationId);
        if (notification == null || !notification.getUserId().equals(userId)) {
            throw new com.ecommerce.common.exception.BizException(404, "通知不存在");
        }

        if (notification.getIsRead() == 0) {
            notification.setIsRead(1);
            notificationMapper.updateById(notification);
        }
    }

    /**
     * 标记全部已读
     */
    @Transactional
    public void markAllRead(Long userId) {
        notificationMapper.update(null,
                new LambdaUpdateWrapper<Notification>()
                        .eq(Notification::getUserId, userId)
                        .eq(Notification::getIsRead, 0)
                        .set(Notification::getIsRead, 1)
        );
    }

    /**
     * 获取未读数量
     */
    public UnreadCountVO getUnreadCount(Long userId) {
        Long count = notificationMapper.selectCount(
                new LambdaQueryWrapper<Notification>()
                        .eq(Notification::getUserId, userId)
                        .eq(Notification::getIsRead, 0)
        );
        return new UnreadCountVO(count);
    }

    /**
     * 将实体转为 VO
     */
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

    /**
     * 通过 WebSocket 推送通知给用户
     */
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
```

- [ ] **Step 6: 验证编译**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn compile -q
```

Expected: 编译可能失败，因为 NotificationWebSocketHandler 尚未创建。继续下一步创建。

- [ ] **Step 7: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add backend/src/main/java/com/ecommerce/notification/entity/ backend/src/main/java/com/ecommerce/notification/mapper/ backend/src/main/java/com/ecommerce/notification/dto/ backend/src/main/java/com/ecommerce/notification/service/
git commit -m "feat(phase7): add Notification entity, mapper, DTOs, and NotificationService"
```

---

### Task 3: 通知触发器 - 订单事件发布 + 事件监听

**Files:**
- Create: `backend/src/main/java/com/ecommerce/notification/event/OrderEvent.java`
- Create: `backend/src/main/java/com/ecommerce/notification/event/OrderEventPublisher.java`
- Create: `backend/src/main/java/com/ecommerce/notification/util/NotificationHelper.java`
- Create: `backend/src/main/java/com/ecommerce/notification/listener/NotificationEventListener.java`

- [ ] **Step 1: 创建 OrderEvent.java**

```java
package com.ecommerce.notification.event;

import lombok.Getter;

/**
 * 订单状态变更事件
 */
@Getter
public class OrderEvent {

    /** 订单ID */
    private final Long orderId;

    /** 订单号 */
    private final String orderNo;

    /** 用户ID */
    private final Long userId;

    /** 变更前状态 */
    private final int oldStatus;

    /** 变更后状态 */
    private final int newStatus;

    /** 订单金额 */
    private final java.math.BigDecimal totalAmount;

    public OrderEvent(Long orderId, String orderNo, Long userId,
                      int oldStatus, int newStatus, java.math.BigDecimal totalAmount) {
        this.orderId = orderId;
        this.orderNo = orderNo;
        this.userId = userId;
        this.oldStatus = oldStatus;
        this.newStatus = newStatus;
        this.totalAmount = totalAmount;
    }
}
```

- [ ] **Step 2: 创建 OrderEventPublisher.java**

```java
package com.ecommerce.notification.event;

import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
@RequiredArgsConstructor
public class OrderEventPublisher {

    private final ApplicationEventPublisher eventPublisher;

    /**
     * 发布订单状态变更事件
     */
    public void publishOrderStatusChanged(Long orderId, String orderNo, Long userId,
                                          int oldStatus, int newStatus, BigDecimal totalAmount) {
        OrderEvent event = new OrderEvent(orderId, orderNo, userId, oldStatus, newStatus, totalAmount);
        eventPublisher.publishEvent(event);
    }
}
```

- [ ] **Step 3: 创建 NotificationHelper.java**

```java
package com.ecommerce.notification.util;

import com.ecommerce.order.service.OrderService;

/**
 * 通知消息格式化工具类
 */
public final class NotificationHelper {

    private NotificationHelper() {
    }

    /**
     * 根据订单状态变更生成通知标题
     */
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

    /**
     * 根据订单状态变更生成通知内容
     */
    public static String getContent(int newStatus, String orderNo, java.math.BigDecimal totalAmount) {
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

    /**
     * 支付超时取消通知内容
     */
    public static String getPaymentTimeoutContent(String orderNo) {
        return String.format("您的订单 %s 因超时未支付已自动取消，如需重新下单请前往商城。", orderNo);
    }
}
```

- [ ] **Step 4: 创建 NotificationEventListener.java**

```java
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

    /**
     * 监听订单状态变更事件，自动发送站内通知
     * 使用 @Async 异步执行，不阻塞主流程
     */
    @Async
    @EventListener
    public void onOrderStatusChanged(OrderEvent event) {
        try {
            int newStatus = event.getNewStatus();

            String title = NotificationHelper.getTitle(newStatus);
            String content = NotificationHelper.getContent(
                    newStatus, event.getOrderNo(), event.getTotalAmount()
            );

            notificationService.send(event.getUserId(), title, content, "ORDER");

            log.info("订单通知已发送: orderId={}, userId={}, status={}",
                    event.getOrderId(), event.getUserId(), newStatus);
        } catch (Exception e) {
            log.error("发送订单通知失败: orderId={}, error={}", event.getOrderId(), e.getMessage(), e);
        }
    }
}
```

- [ ] **Step 5: 验证编译**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn compile -q
```

Expected: 编译可能失败（WebSocket Handler 未创建，以及 @Async 需要线程池配置）。在 Task 4 中完成。

- [ ] **Step 6: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add backend/src/main/java/com/ecommerce/notification/event/ backend/src/main/java/com/ecommerce/notification/util/ backend/src/main/java/com/ecommerce/notification/listener/
git commit -m "feat(phase7): add OrderEvent, OrderEventPublisher, NotificationHelper, and NotificationEventListener"
```

---

### Task 4: WebSocket 实时推送

**Files:**
- Create: `backend/src/main/java/com/ecommerce/notification/websocket/WebSocketSessionManager.java`
- Create: `backend/src/main/java/com/ecommerce/notification/websocket/NotificationWebSocketHandler.java`
- Create: `backend/src/main/java/com/ecommerce/common/config/WebSocketConfig.java`

- [ ] **Step 1: 创建 WebSocketSessionManager.java**

```java
package com.ecommerce.notification.websocket;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketSession;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * WebSocket 会话管理器
 * 维护 userId -> WebSocketSession 的映射关系
 */
@Slf4j
@Component
public class WebSocketSessionManager {

    /**
     * userId -> WebSocketSession 映射
     * 支持同一用户多个设备同时在线（使用 sessionId 区分）
     */
    private final Map<Long, Map<String, WebSocketSession>> userSessions = new ConcurrentHashMap<>();

    /**
     * 注册会话
     */
    public void register(Long userId, WebSocketSession session) {
        userSessions.computeIfAbsent(userId, k -> new ConcurrentHashMap<>())
                .put(session.getId(), session);
        log.info("WebSocket会话注册: userId={}, sessionId={}", userId, session.getId());
    }

    /**
     * 移除会话
     */
    public void remove(WebSocketSession session, Long userId) {
        if (userId != null) {
            Map<String, WebSocketSession> sessions = userSessions.get(userId);
            if (sessions != null) {
                sessions.remove(session.getId());
                if (sessions.isEmpty()) {
                    userSessions.remove(userId);
                }
            }
        }
        log.info("WebSocket会话移除: userId={}, sessionId={}, closeStatus={}",
                userId, session.getId(), session.getCloseStatus());
    }

    /**
     * 发送消息给指定用户的所有在线设备
     *
     * @param userId  用户ID
     * @param message 消息内容
     */
    public void sendToUser(Long userId, String message) {
        Map<String, WebSocketSession> sessions = userSessions.get(userId);
        if (sessions == null || sessions.isEmpty()) {
            log.debug("用户不在线，跳过WebSocket推送: userId={}", userId);
            return;
        }

        sessions.forEach((sessionId, session) -> {
            if (session.isOpen()) {
                try {
                    session.sendMessage(new org.springframework.web.socket.TextMessage(message));
                } catch (IOException e) {
                    log.warn("WebSocket发送消息失败: userId={}, sessionId={}, error={}",
                            userId, sessionId, e.getMessage());
                    // 发送失败，关闭会话
                    closeSession(session, userId);
                }
            } else {
                // 会话已关闭，清理
                closeSession(session, userId);
            }
        });
    }

    /**
     * 获取当前在线用户数
     */
    public int getOnlineCount() {
        return userSessions.size();
    }

    /**
     * 关闭异常会话
     */
    private void closeSession(WebSocketSession session, Long userId) {
        try {
            session.close(CloseStatus.SERVER_ERROR);
        } catch (IOException e) {
            log.warn("关闭WebSocket会话失败: sessionId={}", session.getId());
        }
        remove(session, userId);
    }
}
```

- [ ] **Step 2: 创建 NotificationWebSocketHandler.java**

```java
package com.ecommerce.notification.websocket;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.*;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.Map;

/**
 * 通知 WebSocket 处理器
 * WebSocket 端点: ws://localhost:8080/ws/notifications?token=xxx
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationWebSocketHandler extends TextWebSocketHandler {

    private final WebSocketSessionManager sessionManager;

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        Long userId = extractUserId(session);
        if (userId == null) {
            log.warn("WebSocket连接缺少用户ID，关闭连接: sessionId={}", session.getId());
            session.close(CloseStatus.POLICY_VIOLATION);
            return;
        }

        sessionManager.register(userId, session);

        // 发送连接成功消息
        String welcomeMessage = String.format(
                "{\"type\":\"CONNECTED\",\"data\":{\"message\":\"连接成功\",\"unreadCount\":0}}"
        );
        session.sendMessage(new TextMessage(welcomeMessage));
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        String payload = message.getPayload();

        // 处理心跳 ping
        if ("ping".equalsIgnoreCase(payload.trim())) {
            session.sendMessage(new TextMessage("pong"));
            return;
        }

        // 处理客户端主动请求未读数
        if ("getUnreadCount".equalsIgnoreCase(payload.trim())) {
            Long userId = extractUserId(session);
            // 未读数查询由前端通过 HTTP API 获取，WebSocket 主要用于推送
            // 这里简单回复
            session.sendMessage(new TextMessage(
                    String.format("{\"type\":\"UNREAD_COUNT\",\"data\":{\"count\":0}}")
            ));
            return;
        }

        log.debug("WebSocket收到消息: sessionId={}, payload={}", session.getId(), payload);
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) throws Exception {
        log.error("WebSocket传输错误: sessionId={}, error={}", session.getId(), exception.getMessage());
        Long userId = extractUserId(session);
        sessionManager.remove(session, userId);
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) throws Exception {
        Long userId = extractUserId(session);
        sessionManager.remove(session, userId);
    }

    @Override
    public boolean supportsPartialMessages() {
        return false;
    }

    /**
     * 发送消息给指定用户
     */
    public void sendToUser(Long userId, String message) {
        sessionManager.sendToUser(userId, message);
    }

    /**
     * 从 WebSocket 会话 URI 中提取 userId
     * 连接 URL: ws://localhost:8080/ws/notifications?token=xxx&userId=xxx
     * 实际生产环境应通过 token 解析 userId
     */
    private Long extractUserId(WebSocketSession session) {
        try {
            Map<String, String> params = UriComponentsBuilder
                    .fromUri(session.getUri())
                    .build()
                    .getQueryParams()
                    .toSingleValueMap();

            String userIdStr = params.get("userId");
            if (userIdStr != null && !userIdStr.isEmpty()) {
                return Long.parseLong(userIdStr);
            }
        } catch (Exception e) {
            log.warn("解析WebSocket连接参数失败: sessionId={}, error={}", session.getId(), e.getMessage());
        }
        return null;
    }
}
```

- [ ] **Step 3: 创建 WebSocketConfig.java**

```java
package com.ecommerce.common.config;

import com.ecommerce.notification.websocket.NotificationWebSocketHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
import org.springframework.web.socket.server.HandshakeInterceptor;

import jakarta.servlet.http.HttpServletRequest;

@Configuration
@EnableWebSocket
@RequiredArgsConstructor
public class WebSocketConfig implements WebSocketConfigurer {

    private final NotificationWebSocketHandler notificationWebSocketHandler;

    @Value("${websocket.allowed-origins:*}")
    private String allowedOrigins;

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(notificationWebSocketHandler, "/ws/notifications")
                .setAllowedOrigins(allowedOrigins)
                .addInterceptors(new AuthHandshakeInterceptor());
    }

    /**
     * WebSocket 握手拦截器
     * 在握手阶段可以从 HTTP 请求中提取认证信息
     */
    private static class AuthHandshakeInterceptor implements HandshakeInterceptor {

        @Override
        public boolean beforeHandshake(org.springframework.http.server.ServerHttpRequest request,
                                       org.springframework.http.server.ServerHttpResponse response,
                                       WebSocketHandler wsHandler,
                                       Map<String, Object> attributes) throws Exception {
            // WebSocket 连接通过 query parameter 传递 token 和 userId
            // 实际生产环境应在此验证 JWT token
            if (request instanceof org.springframework.http.server.ServletServerHttpRequest servletRequest) {
                HttpServletRequest httpRequest = servletRequest.getServletRequest();
                String token = httpRequest.getParameter("token");
                String userId = httpRequest.getParameter("userId");

                if (userId != null) {
                    attributes.put("userId", Long.parseLong(userId));
                }
                if (token != null) {
                    attributes.put("token", token);
                }
            }
            return true;
        }

        @Override
        public void afterHandshake(org.springframework.http.server.ServerHttpRequest request,
                                    org.springframework.http.server.ServerHttpResponse response,
                                    WebSocketHandler wsHandler, Exception exception) {
            // 握手后无需处理
        }
    }
}
```

- [ ] **Step 4: 修改 SecurityConfig.java - 允许 WebSocket 握手**

在 `SecurityConfig.java` 中，为 WebSocket 端点添加允许规则。在现有的 `.requestMatchers("/api/payment/mock-callback").permitAll()` 之后添加：

```java
.requestMatchers("/ws/**").permitAll()
```

完整的 `authorizeHttpRequests` 部分应为：

```java
.authorizeHttpRequests(auth -> auth
        .requestMatchers(
                "/api/auth/**",
                "/doc.html",
                "/v3/api-docs/**",
                "/swagger-ui/**",
                "/swagger-resources/**",
                "/webjars/**"
        ).permitAll()
        .requestMatchers(HttpMethod.GET, "/api/products/**", "/api/categories/**").permitAll()
        .requestMatchers(HttpMethod.GET, "/api/search/**").permitAll()
        .requestMatchers(HttpMethod.GET, "/api/seckill/list").permitAll()
        .requestMatchers("/api/payment/mock-callback").permitAll()
        .requestMatchers("/ws/**").permitAll()
        .requestMatchers("/api/admin/**").hasRole("ADMIN")
        .anyRequest().authenticated()
)
```

- [ ] **Step 5: 添加 @EnableAsync 到 Application.java**

修改 `Application.java`，添加 `@EnableAsync` 注解以支持 `@Async` 异步事件监听：

```java
package com.ecommerce;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@MapperScan("com.ecommerce.*.mapper")
@EnableAsync
@EnableScheduling
public class Application {
    public static void main(String[] args) {
        SpringApplication.run(Application.class, args);
    }
}
```

- [ ] **Step 6: 验证编译**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn compile -q
```

Expected: 编译成功。

- [ ] **Step 7: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add backend/src/main/java/com/ecommerce/notification/websocket/ backend/src/main/java/com/ecommerce/common/config/WebSocketConfig.java backend/src/main/java/com/ecommerce/common/config/SecurityConfig.java backend/src/main/java/com/ecommerce/Application.java
git commit -m "feat(phase7): add WebSocket real-time notification push, session manager, and config"
```

---

### Task 5: 通知 Controller

**Files:**
- Create: `backend/src/main/java/com/ecommerce/notification/controller/NotificationController.java`

- [ ] **Step 1: 创建 NotificationController.java**

```java
package com.ecommerce.notification.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ecommerce.common.result.Result;
import com.ecommerce.notification.dto.NotificationVO;
import com.ecommerce.notification.dto.UnreadCountVO;
import com.ecommerce.notification.service.NotificationService;
import com.ecommerce.security.SecurityUserDetails;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
@Tag(name = "站内通知接口", description = "通知列表、标记已读、WebSocket连接")
public class NotificationController {

    private final NotificationService notificationService;

    /**
     * 分页查询通知列表
     */
    @GetMapping
    @Operation(summary = "分页查询通知列表")
    public Result<Page<NotificationVO>> list(
            @AuthenticationPrincipal SecurityUserDetails userDetails,
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "10") int pageSize) {
        return Result.success(notificationService.listNotifications(userDetails.getUserId(), pageNum, pageSize));
    }

    /**
     * 获取未读通知数量
     */
    @GetMapping("/unread-count")
    @Operation(summary = "获取未读通知数量")
    public Result<UnreadCountVO> unreadCount(
            @AuthenticationPrincipal SecurityUserDetails userDetails) {
        return Result.success(notificationService.getUnreadCount(userDetails.getUserId()));
    }

    /**
     * 标记单条通知已读
     */
    @PutMapping("/{id}/read")
    @Operation(summary = "标记单条通知已读")
    public Result<Void> markRead(
            @AuthenticationPrincipal SecurityUserDetails userDetails,
            @PathVariable Long id) {
        notificationService.markRead(userDetails.getUserId(), id);
        return Result.success();
    }

    /**
     * 标记全部已读
     */
    @PutMapping("/read-all")
    @Operation(summary = "标记全部通知已读")
    public Result<Void> markAllRead(
            @AuthenticationPrincipal SecurityUserDetails userDetails) {
        notificationService.markAllRead(userDetails.getUserId());
        return Result.success();
    }
}
```

- [ ] **Step 2: 验证编译**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn compile -q
```

Expected: 编译成功。

- [ ] **Step 3: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add backend/src/main/java/com/ecommerce/notification/controller/
git commit -m "feat(phase7): add NotificationController with list, unread-count, mark-read APIs"
```

---

### Task 6: 支付超时自动取消 + 在订单流程中发布事件

**Files:**
- Create: `backend/src/main/java/com/ecommerce/order/task/PaymentTimeoutTask.java`

- [ ] **Step 1: 创建 PaymentTimeoutTask.java**

```java
package com.ecommerce.order.task;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ecommerce.notification.event.OrderEventPublisher;
import com.ecommerce.notification.service.NotificationService;
import com.ecommerce.notification.util.NotificationHelper;
import com.ecommerce.order.entity.Order;
import com.ecommerce.order.entity.OrderItem;
import com.ecommerce.order.mapper.OrderItemMapper;
import com.ecommerce.order.mapper.OrderMapper;
import com.ecommerce.product.service.ProductSkuService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 支付超时自动取消定时任务
 * 每60秒扫描一次，将超过15分钟未支付的订单自动取消并恢复库存
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentTimeoutTask {

    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final ProductSkuService productSkuService;
    private final NotificationService notificationService;
    private final OrderEventPublisher orderEventPublisher;

    /** 支付超时时间（分钟） */
    private static final int PAYMENT_TIMEOUT_MINUTES = 15;

    /**
     * 每60秒扫描一次超时未支付订单
     * 使用 fixedDelay 保证上一次执行完成后间隔60秒再执行
     */
    @Scheduled(fixedDelay = 60_000)
    @Transactional(rollbackFor = Exception.class)
    public void cancelTimeoutOrders() {
        LocalDateTime threshold = LocalDateTime.now().minusMinutes(PAYMENT_TIMEOUT_MINUTES);

        // 查询所有超时未支付的订单
        List<Order> timeoutOrders = orderMapper.selectList(
                new LambdaQueryWrapper<Order>()
                        .eq(Order::getStatus, 0)  // 待支付
                        .lt(Order::getCreateTime, threshold)
                        .last("LIMIT 100")  // 每次最多处理100条
        );

        if (timeoutOrders.isEmpty()) {
            return;
        }

        log.info("开始处理超时未支付订单: count={}", timeoutOrders.size());

        for (Order order : timeoutOrders) {
            try {
                cancelOrderAndRestoreStock(order);
                log.info("超时订单已自动取消: orderId={}, orderNo={}", order.getId(), order.getOrderNo());
            } catch (Exception e) {
                log.error("超时订单自动取消失败: orderId={}, orderNo={}, error={}",
                        order.getId(), order.getOrderNo(), e.getMessage(), e);
            }
        }
    }

    /**
     * 取消订单并恢复库存
     */
    private void cancelOrderAndRestoreStock(Order order) {
        // 恢复 SKU 库存
        List<OrderItem> items = orderItemMapper.selectList(
                new LambdaQueryWrapper<OrderItem>()
                        .eq(OrderItem::getOrderId, order.getId())
        );
        for (OrderItem item : items) {
            productSkuService.addStock(item.getSkuId(), item.getQuantity());
        }

        // 更新订单状态为已取消
        order.setStatus(5); // 已取消
        orderMapper.updateById(order);

        // 发送超时取消通知
        String title = "订单超时自动取消";
        String content = NotificationHelper.getPaymentTimeoutContent(order.getOrderNo());
        notificationService.send(order.getUserId(), title, content, "ORDER");

        // 发布订单状态变更事件（供其他监听器处理）
        orderEventPublisher.publishOrderStatusChanged(
                order.getId(),
                order.getOrderNo(),
                order.getUserId(),
                0,  // 旧状态: 待支付
                5,  // 新状态: 已取消
                order.getTotalAmount()
        );
    }
}
```

- [ ] **Step 2: 在 OrderService 关键方法中添加事件发布**

需要在已有的 `OrderService` 中的以下方法末尾添加事件发布代码：

**OrderService 需要注入 OrderEventPublisher：**

在 OrderService 的字段声明区域添加：

```java
private final OrderEventPublisher orderEventPublisher;
```

**在 createOrder() 方法的 `return order;` 之前添加：**

```java
        // 发布订单创建事件
        orderEventPublisher.publishOrderStatusChanged(
                order.getId(),
                order.getOrderNo(),
                userId,
                -1,  // 旧状态: 无
                OrderService.STATUS_PENDING_PAY,
                order.getTotalAmount()
        );
```

**在 cancelOrder() 方法中 `order.setStatus(STATUS_CANCELLED);` 之前添加事件发布，在 `orderMapper.updateById(order);` 之后添加：**

```java
        // 记录旧状态用于事件
        int oldStatus = order.getStatus();
```

然后在 `orderMapper.updateById(order);` 之后添加：

```java
        // 发布订单取消事件
        orderEventPublisher.publishOrderStatusChanged(
                orderId,
                order.getOrderNo(),
                userId,
                oldStatus,
                OrderService.STATUS_CANCELLED,
                order.getTotalAmount()
        );
```

**在 shipOrder() 方法中 `orderMapper.updateById(order);` 之后添加：**

```java
        // 发布订单发货事件
        orderEventPublisher.publishOrderStatusChanged(
                orderId,
                order.getOrderNo(),
                order.getUserId(),
                oldStatus,
                OrderService.STATUS_SHIPPED,
                order.getTotalAmount()
        );
```

（需要在 shipOrder 开头记录 `int oldStatus = order.getStatus();`）

**在 completeOrder() 方法中 `orderMapper.updateById(order);` 之后添加：**

```java
        // 发布订单完成事件
        orderEventPublisher.publishOrderStatusChanged(
                orderId,
                order.getOrderNo(),
                userId,
                oldStatus,
                OrderService.STATUS_COMPLETED,
                order.getTotalAmount()
        );
```

（需要在 completeOrder 开头记录 `int oldStatus = order.getStatus();`）

**在 PaymentService.mockPayCallback() 方法中，更新订单状态成功后添加事件发布：**

在 PaymentService 中注入 `OrderEventPublisher`：

```java
private final OrderEventPublisher orderEventPublisher;
```

在 `orderService.updateOrderStatus(order.getId(), OrderService.STATUS_PAID);` 之后添加：

```java
            // 发布支付成功事件
            orderEventPublisher.publishOrderStatusChanged(
                    order.getId(),
                    order.getOrderNo(),
                    order.getUserId(),
                    OrderService.STATUS_PENDING_PAY,
                    OrderService.STATUS_PAID,
                    order.getTotalAmount()
            );
```

- [ ] **Step 3: 验证编译**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn compile -q
```

Expected: 编译成功。

- [ ] **Step 4: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add backend/src/main/java/com/ecommerce/order/task/ backend/src/main/java/com/ecommerce/order/service/OrderService.java backend/src/main/java/com/ecommerce/order/service/PaymentService.java
git commit -m "feat(phase7): add payment timeout auto-cancel scheduled task and order event publishing"
```

---

### Task 7: 验收测试

**Files:**
- Create: `backend/src/test/java/com/ecommerce/notification/service/NotificationServiceTest.java`
- Create: `backend/src/test/java/com/ecommerce/notification/listener/NotificationEventListenerTest.java`

- [ ] **Step 1: 创建 NotificationServiceTest.java**

```java
package com.ecommerce.notification.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ecommerce.notification.entity.Notification;
import com.ecommerce.notification.mapper.NotificationMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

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
        assertEquals("测试内容", notification.getContent());
        assertEquals("ORDER", notification.getType());
        assertEquals(0, notification.getIsRead());
    }

    @Test
    void testListNotifications() {
        // 发送多条通知
        notificationService.send(TEST_USER_ID, "标题1", "内容1", "ORDER");
        notificationService.send(TEST_USER_ID, "标题2", "内容2", "SYSTEM");
        notificationService.send(TEST_USER_ID, "标题3", "内容3", "PROMOTION");

        var page = notificationService.listNotifications(TEST_USER_ID, 1, 10);
        assertNotNull(page);
        assertEquals(3, page.getTotal());
        assertEquals(3, page.getRecords().size());

        // 按创建时间降序排列，第一条应该是标题3
        assertEquals("标题3", page.getRecords().get(0).getTitle());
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

        // 第一次标记已读
        notificationService.markRead(TEST_USER_ID, notification.getId());
        // 第二次标记已读（幂等，不应报错）
        assertDoesNotThrow(() -> notificationService.markRead(TEST_USER_ID, notification.getId()));

        Notification updated = notificationMapper.selectById(notification.getId());
        assertEquals(1, updated.getIsRead());
    }
}
```

- [ ] **Step 2: 创建 NotificationEventListenerTest.java**

```java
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

        // 等待异步事件处理完成
        Thread.sleep(2000);

        // 验证通知已创建
        Long count = notificationMapper.selectCount(
                new LambdaQueryWrapper<Notification>()
                        .eq(Notification::getUserId, TEST_USER_ID)
                        .eq(Notification::getType, "ORDER")
        );

        assertTrue(count > 0, "应收到订单创建通知");

        Notification notification = notificationMapper.selectOne(
                new LambdaQueryWrapper<Notification>()
                        .eq(Notification::getUserId, TEST_USER_ID)
                        .eq(Notification::getType, "ORDER")
                        .last("LIMIT 1")
        );

        assertNotNull(notification);
        assertTrue(notification.getTitle().contains("创建成功"));
        assertTrue(notification.getContent().contains("20260601000001"));
        assertEquals(0, notification.getIsRead());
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
        assertTrue(notification.getContent().contains("199.50"));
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

    @Test
    void testOrderCompletedEvent() throws InterruptedException {
        OrderEvent event = new OrderEvent(
                4L, "20260601000004", TEST_USER_ID,
                3, 4, new BigDecimal("88.88")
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
        assertTrue(notification.getTitle().contains("已完成"));
    }
}
```

- [ ] **Step 3: 运行 NotificationServiceTest**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn test -Dtest=NotificationServiceTest -q
```

Expected: 全部测试通过。

- [ ] **Step 4: 运行 NotificationEventListenerTest**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn test -Dtest=NotificationEventListenerTest -q
```

Expected: 全部测试通过。

- [ ] **Step 5: 端到端手动验收**

启动应用后执行以下验收步骤：

```bash
# 1. 确保所有服务运行
docker-compose up -d
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn spring-boot:run &
sleep 20

# 2. 登录获取Token
TOKEN=$(curl -s -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"admin123"}' | grep -o '"accessToken":"[^"]*"' | cut -d'"' -f4)
echo "Token: $TOKEN"

# 3. 查询未读通知数
curl -s http://localhost:8080/api/notifications/unread-count \
  -H "Authorization: Bearer $TOKEN"

# 4. 查询通知列表
curl -s "http://localhost:8080/api/notifications?pageNum=1&pageSize=10" \
  -H "Authorization: Bearer $TOKEN"

# 5. 测试 WebSocket 连接（使用 wscat 或浏览器控制台）
# wscat -c "ws://localhost:8080/ws/notifications?userId=1&token=$TOKEN"
# 发送 ping，应收到 pong

# 6. 创建一个订单（触发通知）
curl -s -X POST http://localhost:8080/api/orders \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d '{"cartItemIds":[1],"addressId":1}'

# 7. 查询未读通知数（应+1）
curl -s http://localhost:8080/api/notifications/unread-count \
  -H "Authorization: Bearer $TOKEN"

# 8. 查询通知列表（应包含订单创建通知）
curl -s "http://localhost:8080/api/notifications?pageNum=1&pageSize=10" \
  -H "Authorization: Bearer $TOKEN"

# 9. 标记单条已读
curl -s -X PUT http://localhost:8080/api/notifications/1/read \
  -H "Authorization: Bearer $TOKEN"

# 10. 标记全部已读
curl -s -X PUT http://localhost:8080/api/notifications/read-all \
  -H "Authorization: Bearer $TOKEN"

# 11. 确认未读数为0
curl -s http://localhost:8080/api/notifications/unread-count \
  -H "Authorization: Bearer $TOKEN"

# 12. 验证超时取消（创建订单后等待15分钟，或临时修改超时时间测试）
# 查看日志应看到 PaymentTimeoutTask 扫描日志
```

WebSocket 验收（浏览器控制台）：

```javascript
// 在浏览器控制台中测试 WebSocket 连接
const ws = new WebSocket('ws://localhost:8080/ws/notifications?userId=1');
ws.onopen = () => console.log('WebSocket connected');
ws.onmessage = (event) => console.log('Received:', event.data);
// 发送心跳
ws.send('ping'); // 应收到 pong

// 创建一个订单，WebSocket 应收到推送
```

- [ ] **Step 6: 验收清单**

| # | 功能 | 预期结果 |
|---|------|---------|
| 1 | `GET /api/notifications` 通知列表 | 返回分页列表，按时间降序，含 typeText |
| 2 | `GET /api/notifications/unread-count` | 返回未读数量 |
| 3 | `PUT /api/notifications/{id}/read` | 标记单条已读 |
| 4 | `PUT /api/notifications/read-all` | 标记全部已读，未读数变0 |
| 5 | `ws://localhost:8080/ws/notifications` | WebSocket 连接成功 |
| 6 | WebSocket ping/pong | 发送 ping，收到 pong |
| 7 | 订单创建触发通知 | 创建订单后收到 "订单创建成功" 通知 |
| 8 | 订单支付触发通知 | 模拟支付后收到 "支付成功" 通知 |
| 9 | 订单取消触发通知 | 取消订单后收到 "订单已取消" 通知 |
| 10 | WebSocket 实时推送 | 创建订单时 WebSocket 收到 JSON 推送 |
| 11 | 超时自动取消 | 15分钟未支付订单自动取消，库存恢复，发送通知 |
| 12 | @EnableScheduling 生效 | 应用启动后日志可见定时任务 |
| 13 | @EnableAsync 生效 | 事件监听异步执行，不阻塞主流程 |
| 14 | Knife4j 文档 | `/doc.html` 展示通知相关接口 |

- [ ] **Step 7: Final Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add backend/src/test/java/com/ecommerce/notification/
git commit -m "test(phase7): add NotificationService and NotificationEventListener unit tests"
```

---

## Phase 7 完成标志

- [ ] notification 表创建成功
- [ ] WebSocket 依赖已添加到 pom.xml
- [ ] Notification 实体、Mapper、DTO、Service 全部创建完成
- [ ] OrderEvent / OrderEventPublisher 事件机制工作正常
- [ ] NotificationEventListener 异步监听订单事件并发送通知
- [ ] NotificationHelper 格式化中文通知消息
- [ ] WebSocketConfig 配置正确，握手拦截器正常工作
- [ ] WebSocketSessionManager 维护 userId -> Session 映射
- [ ] NotificationWebSocketHandler 处理连接/心跳/消息/断开
- [ ] NotificationController 提供 REST API（列表/未读数/标记已读/全部已读）
- [ ] PaymentTimeoutTask 每60秒扫描超时未支付订单并自动取消
- [ ] 超时取消时恢复 SKU 库存并发送通知
- [ ] OrderService / PaymentService 中发布订单状态变更事件
- [ ] Application.java 添加 @EnableScheduling 和 @EnableAsync
- [ ] SecurityConfig 放行 WebSocket 端点 /ws/**
- [ ] 所有单元测试通过
- [ ] Knife4j 文档展示完整通知接口

## 下一步

Phase 7 完成后，平台核心功能（用户、商品、购物车、订单、支付、秒杀、搜索、通知）已全部实现。后续可进行性能优化、前端对接、部署上线等集成工作。
