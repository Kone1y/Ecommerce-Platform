package com.ecommerce.user.controller;

import com.ecommerce.common.result.Result;
import com.ecommerce.security.SecurityUserDetails;
import com.ecommerce.user.dto.UpdateUserRequest;
import com.ecommerce.user.entity.User;
import com.ecommerce.user.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/user")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @GetMapping("/info")
    public Result<User> getUserInfo(@AuthenticationPrincipal SecurityUserDetails userDetails) {
        User user = userService.getById(userDetails.getUserId());
        user.setPasswordHash(null);
        return Result.success(user);
    }

    @PutMapping("/info")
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
