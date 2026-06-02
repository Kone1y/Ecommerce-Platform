package com.ecommerce.user.controller;

import com.ecommerce.common.result.Result;
import com.ecommerce.security.SecurityUserDetails;
import com.ecommerce.user.dto.UpdateUserRequest;
import com.ecommerce.user.entity.User;
import com.ecommerce.user.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/user")
@RequiredArgsConstructor
@Tag(name = "用户接口", description = "用户信息查询与修改")
@SecurityRequirement(name = "Bearer")
public class UserController {

    private final UserService userService;

    @GetMapping("/info")
    @Operation(summary = "获取当前用户信息", description = "根据登录令牌获取当前用户的详细信息")
    public Result<User> getUserInfo(@AuthenticationPrincipal SecurityUserDetails userDetails) {
        User user = userService.getById(userDetails.getUserId());
        user.setPasswordHash(null);
        return Result.success(user);
    }

    @PutMapping("/info")
    @Operation(summary = "更新用户信息", description = "修改当前用户的昵称、邮箱、手机号或头像")
    public Result<Void> updateUserInfo(@AuthenticationPrincipal SecurityUserDetails userDetails,
                                       @Valid @RequestBody UpdateUserRequest request) {
        Long userId = userDetails.getUserId();
        if (request.getNickname() != null) {
            userService.updateNickname(userId, request.getNickname());
        }
        if (request.getEmail() != null) {
            userService.updateEmail(userId, request.getEmail());
        }
        if (request.getPhone() != null) {
            userService.updatePhone(userId, request.getPhone());
        }
        if (request.getAvatar() != null) {
            userService.updateAvatar(userId, request.getAvatar());
        }
        return Result.success();
    }
}
