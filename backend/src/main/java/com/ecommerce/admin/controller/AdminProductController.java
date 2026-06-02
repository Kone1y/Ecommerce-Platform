package com.ecommerce.admin.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ecommerce.admin.dto.AdminProductQueryRequest;
import com.ecommerce.admin.dto.AdminProductRequest;
import com.ecommerce.admin.dto.AdminProductUpdateRequest;
import com.ecommerce.admin.service.AdminProductService;
import com.ecommerce.common.annotation.AdminOnly;
import com.ecommerce.common.result.PageResult;
import com.ecommerce.common.result.Result;
import com.ecommerce.common.service.MinioService;
import com.ecommerce.product.entity.Product;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

@RestController
@RequestMapping("/api/admin/products")
@RequiredArgsConstructor
@Tag(name = "商品管理接口（管理员）", description = "商品CRUD、上下架、图片上传管理")
@SecurityRequirement(name = "Bearer")
public class AdminProductController {

    private final AdminProductService adminProductService;
    private final MinioService minioService;

    @GetMapping
    @Operation(summary = "分页查询商品列表", description = "管理员分页查询所有商品")
    @AdminOnly
    public Result<PageResult<Product>> list(AdminProductQueryRequest request) {
        Page<Product> page = adminProductService.listProducts(request);
        return Result.success(new PageResult<>(
                page.getRecords(), page.getTotal(), page.getCurrent(), page.getSize()
        ));
    }

    @PostMapping
    @Operation(summary = "创建商品", description = "管理员创建新商品")
    @AdminOnly
    public Result<Long> create(@Valid @RequestBody AdminProductRequest request) {
        Long productId = adminProductService.createProduct(request);
        return Result.success(productId);
    }

    @PutMapping("/{id}")
    @Operation(summary = "更新商品", description = "管理员修改商品信息")
    @AdminOnly
    public Result<Void> update(@PathVariable Long id,
                               @Valid @RequestBody AdminProductUpdateRequest request) {
        adminProductService.updateProduct(id, request);
        return Result.success();
    }

    @PutMapping("/{id}/status")
    @Operation(summary = "更新商品状态", description = "管理员设置商品上架或下架")
    @AdminOnly
    public Result<Void> updateStatus(@PathVariable Long id,
                                      @RequestBody Map<String, Integer> body) {
        Integer status = body.get("status");
        if (status == null || (status != 0 && status != 1)) {
            return Result.error(400, "status 只能为 0（下架）或 1（上架）");
        }
        adminProductService.updateProductStatus(id, status);
        return Result.success();
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "删除商品", description = "管理员删除指定商品")
    @AdminOnly
    public Result<Void> delete(@PathVariable Long id) {
        adminProductService.deleteProduct(id);
        return Result.success();
    }

    @PostMapping("/upload")
    @Operation(summary = "上传商品图片", description = "管理员上传商品图片至MinIO存储")
    @AdminOnly
    public Result<String> uploadImage(@RequestParam("file") MultipartFile file) {
        return Result.success(minioService.upload(file, "product"));
    }
}
