package com.ecommerce.admin.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ecommerce.admin.dto.AdminUserQueryRequest;
import com.ecommerce.admin.service.AdminUserService;
import com.ecommerce.common.annotation.AdminOnly;
import com.ecommerce.common.result.PageResult;
import com.ecommerce.common.result.Result;
import com.ecommerce.user.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/admin/users")
@RequiredArgsConstructor
public class AdminUserController {

    private final AdminUserService adminUserService;

    @GetMapping
    @AdminOnly
    public Result<PageResult<User>> list(AdminUserQueryRequest request) {
        Page<User> page = adminUserService.listUsers(request);
        return Result.success(new PageResult<>(
                page.getRecords(), page.getTotal(), page.getCurrent(), page.getSize()
        ));
    }

    @GetMapping("/{id}")
    @AdminOnly
    public Result<User> detail(@PathVariable Long id) {
        return Result.success(adminUserService.getUserDetail(id));
    }

    @PutMapping("/{id}/status")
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
