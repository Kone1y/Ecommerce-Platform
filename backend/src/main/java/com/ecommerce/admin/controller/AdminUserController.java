package com.ecommerce.admin.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ecommerce.admin.dto.AdminUserQueryRequest;
import com.ecommerce.admin.service.AdminUserService;
import com.ecommerce.common.annotation.AdminOnly;
import com.ecommerce.common.result.PageResult;
import com.ecommerce.common.result.Result;
import com.ecommerce.user.entity.User;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/admin/users")
@RequiredArgsConstructor
@Tag(name = "用户管理接口（管理员）", description = "用户查询与账号状态管理")
@SecurityRequirement(name = "Bearer")
public class AdminUserController {

    private final AdminUserService adminUserService;

    @GetMapping
    @Operation(summary = "分页查询用户列表", description = "管理员分页查询所有用户")
    @AdminOnly
    public Result<PageResult<User>> list(AdminUserQueryRequest request) {
        Page<User> page = adminUserService.listUsers(request);
        return Result.success(new PageResult<>(
                page.getRecords(), page.getTotal(), page.getCurrent(), page.getSize()
        ));
    }

    @GetMapping("/{id}")
    @Operation(summary = "获取用户详情", description = "管理员查看指定用户详细信息")
    @AdminOnly
    public Result<User> detail(@PathVariable Long id) {
        return Result.success(adminUserService.getUserDetail(id));
    }

    @PutMapping("/{id}/status")
    @Operation(summary = "更新用户状态", description = "管理员启用或禁用指定用户账号")
    @AdminOnly
    public Result<Void> updateStatus(@PathVariable Long id,
                                     @RequestBody Map<String, Integer> body) {
        Integer status = body.get("status");
        if (status == null || (status != 0 && status != 1)) {
            return Result.error(400, "status 只能为 0（禁用）或 1（启用）");
        }
        adminUserService.updateUserStatus(id, status);
        return Result.success();
    }
}
