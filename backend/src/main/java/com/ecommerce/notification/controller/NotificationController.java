package com.ecommerce.notification.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ecommerce.common.result.Result;
import com.ecommerce.notification.dto.NotificationVO;
import com.ecommerce.notification.dto.UnreadCountVO;
import com.ecommerce.notification.service.NotificationService;
import com.ecommerce.security.SecurityUserDetails;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
@Tag(name = "通知接口", description = "通知列表查询、标记已读、WebSocket连接")
@SecurityRequirement(name = "Bearer")
public class NotificationController {

    private final NotificationService notificationService;

    @GetMapping
    @Operation(summary = "分页查询通知列表")
    public Result<Page<NotificationVO>> list(
            @AuthenticationPrincipal SecurityUserDetails userDetails,
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "10") int pageSize) {
        return Result.success(notificationService.listNotifications(userDetails.getUserId(), pageNum, pageSize));
    }

    @GetMapping("/unread-count")
    @Operation(summary = "获取未读通知数量")
    public Result<UnreadCountVO> unreadCount(
            @AuthenticationPrincipal SecurityUserDetails userDetails) {
        return Result.success(notificationService.getUnreadCount(userDetails.getUserId()));
    }

    @PutMapping("/{id}/read")
    @Operation(summary = "标记单条通知已读")
    public Result<Void> markRead(
            @AuthenticationPrincipal SecurityUserDetails userDetails,
            @PathVariable Long id) {
        notificationService.markRead(userDetails.getUserId(), id);
        return Result.success();
    }

    @PutMapping("/read-all")
    @Operation(summary = "标记全部已读")
    public Result<Void> markAllRead(
            @AuthenticationPrincipal SecurityUserDetails userDetails) {
        notificationService.markAllRead(userDetails.getUserId());
        return Result.success();
    }
}
