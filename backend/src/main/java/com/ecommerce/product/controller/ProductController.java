package com.ecommerce.product.controller;

import com.ecommerce.common.result.PageResult;
import com.ecommerce.common.result.Result;
import com.ecommerce.product.dto.ProductDetailResponse;
import com.ecommerce.product.dto.ProductListRequest;
import com.ecommerce.product.entity.Product;
import com.ecommerce.product.service.ProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
@Tag(name = "商品接口", description = "商品列表查询与商品详情")
public class ProductController {

    private final ProductService productService;

    @GetMapping
    @Operation(summary = "获取商品列表", description = "分页查询商品列表，支持分类筛选和排序")
    public Result<PageResult<Product>> list(ProductListRequest request) {
        return Result.success(productService.listProducts(request));
    }

    @GetMapping("/{id}")
    @Operation(summary = "获取商品详情", description = "根据商品ID获取商品详情，包含SKU信息")
    public Result<ProductDetailResponse> detail(@PathVariable Long id) {
        return Result.success(productService.getProductDetail(id));
    }
}
