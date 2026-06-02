package com.ecommerce.category.controller;

import com.ecommerce.category.dto.CategoryRequest;
import com.ecommerce.category.dto.CategoryTreeResponse;
import com.ecommerce.category.entity.Category;
import com.ecommerce.category.service.CategoryService;
import com.ecommerce.common.result.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/categories")
@RequiredArgsConstructor
@Tag(name = "商品分类接口", description = "分类树形结构查询与管理（管理操作需要管理员权限）")
public class CategoryController {

    private final CategoryService categoryService;

    @GetMapping("/tree")
    @Operation(summary = "获取分类树", description = "获取所有商品分类的树形结构")
    public Result<List<CategoryTreeResponse>> getTree() {
        return Result.success(categoryService.getTree());
    }

    @GetMapping("/list")
    @Operation(summary = "获取分类列表", description = "获取所有分类的平铺列表（管理员）")
    @SecurityRequirement(name = "Bearer")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<List<Category>> listAll() {
        return Result.success(categoryService.listAll());
    }

    @GetMapping("/{id}")
    @Operation(summary = "获取分类详情", description = "根据ID获取分类详情（管理员）")
    @SecurityRequirement(name = "Bearer")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Category> getById(@PathVariable Long id) {
        return Result.success(categoryService.getById(id));
    }

    @PostMapping
    @Operation(summary = "创建分类", description = "新增一个商品分类（管理员）")
    @SecurityRequirement(name = "Bearer")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Void> create(@Valid @RequestBody CategoryRequest request) {
        categoryService.create(request);
        return Result.success();
    }

    @PutMapping("/{id}")
    @Operation(summary = "更新分类", description = "修改指定ID的分类信息（管理员）")
    @SecurityRequirement(name = "Bearer")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody CategoryRequest request) {
        categoryService.update(id, request);
        return Result.success();
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "删除分类", description = "删除指定ID的商品分类（管理员）")
    @SecurityRequirement(name = "Bearer")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Void> delete(@PathVariable Long id) {
        categoryService.delete(id);
        return Result.success();
    }

    @PutMapping("/{id}/status")
    @Operation(summary = "更新分类状态", description = "启用或禁用指定分类（管理员）")
    @SecurityRequirement(name = "Bearer")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Void> updateStatus(@PathVariable Long id, @RequestParam Integer status) {
        categoryService.updateStatus(id, status);
        return Result.success();
    }
}
