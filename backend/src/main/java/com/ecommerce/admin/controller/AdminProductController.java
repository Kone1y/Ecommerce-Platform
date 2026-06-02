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
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

@RestController
@RequestMapping("/api/admin/products")
@RequiredArgsConstructor
public class AdminProductController {

    private final AdminProductService adminProductService;
    private final MinioService minioService;

    @GetMapping
    @AdminOnly
    public Result<PageResult<Product>> list(AdminProductQueryRequest request) {
        Page<Product> page = adminProductService.listProducts(request);
        return Result.success(new PageResult<>(
                page.getRecords(), page.getTotal(), page.getCurrent(), page.getSize()
        ));
    }

    @PostMapping
    @AdminOnly
    public Result<Long> create(@Valid @RequestBody AdminProductRequest request) {
        Long productId = adminProductService.createProduct(request);
        return Result.success(productId);
    }

    @PutMapping("/{id}")
    @AdminOnly
    public Result<Void> update(@PathVariable Long id,
                               @Valid @RequestBody AdminProductUpdateRequest request) {
        adminProductService.updateProduct(id, request);
        return Result.success();
    }

    @PutMapping("/{id}/status")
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
    @AdminOnly
    public Result<Void> delete(@PathVariable Long id) {
        adminProductService.deleteProduct(id);
        return Result.success();
    }

    @PostMapping("/upload")
    @AdminOnly
    public Result<String> uploadImage(@RequestParam("file") MultipartFile file) {
        return Result.success(minioService.upload(file, "product"));
    }
}
