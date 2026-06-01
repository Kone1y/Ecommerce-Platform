package com.ecommerce.product.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ecommerce.category.entity.Category;
import com.ecommerce.category.mapper.CategoryMapper;
import com.ecommerce.common.exception.BizException;
import com.ecommerce.common.result.PageResult;
import com.ecommerce.product.dto.ProductDetailResponse;
import com.ecommerce.product.dto.ProductListRequest;
import com.ecommerce.product.dto.SkuItem;
import com.ecommerce.product.entity.Product;
import com.ecommerce.product.entity.ProductSku;
import com.ecommerce.product.mapper.ProductMapper;
import com.ecommerce.product.mapper.ProductSkuMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ProductService {

    private final ProductMapper productMapper;
    private final ProductSkuMapper productSkuMapper;
    private final CategoryMapper categoryMapper;

    public PageResult<Product> listProducts(ProductListRequest request) {
        LambdaQueryWrapper<Product> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Product::getStatus, 1);
        if (request.getKeyword() != null && !request.getKeyword().isBlank()) {
            wrapper.like(Product::getName, request.getKeyword());
        }
        if (request.getCategoryId() != null) {
            wrapper.eq(Product::getCategoryId, request.getCategoryId());
        }
        if (request.getMinPrice() != null) {
            wrapper.ge(Product::getPrice, request.getMinPrice());
        }
        if (request.getMaxPrice() != null) {
            wrapper.le(Product::getPrice, request.getMaxPrice());
        }
        applySorting(wrapper, request);
        Page<Product> page = new Page<>(request.getPageNum(), request.getPageSize());
        Page<Product> result = productMapper.selectPage(page, wrapper);
        return new PageResult<>(result.getRecords(), result.getTotal(), result.getCurrent(), result.getSize());
    }

    public ProductDetailResponse getProductDetail(Long id) {
        Product product = productMapper.selectById(id);
        if (product == null || product.getStatus() == 0) {
            throw new BizException(404, "商品不存在或已下架");
        }
        ProductDetailResponse response = new ProductDetailResponse();
        response.setId(product.getId());
        response.setName(product.getName());
        response.setDescription(product.getDescription());
        response.setCategoryId(product.getCategoryId());
        response.setMainImage(product.getMainImage());
        response.setImages(product.getImages());
        response.setPrice(product.getPrice());
        response.setStatus(product.getStatus());
        response.setSaleCount(product.getSaleCount());
        response.setCreateTime(product.getCreateTime());
        Category category = categoryMapper.selectById(product.getCategoryId());
        if (category != null) response.setCategoryName(category.getName());
        List<ProductSku> skuList = productSkuMapper.selectList(
                new LambdaQueryWrapper<ProductSku>().eq(ProductSku::getProductId, id)
        );
        response.setSkuList(skuList.stream()
                .map(sku -> new SkuItem(sku.getId(), sku.getSkuName(), sku.getPrice(), sku.getStock(), sku.getAttributes()))
                .toList());
        return response;
    }

    public Product getById(Long id) {
        Product product = productMapper.selectById(id);
        if (product == null) throw new BizException(404, "商品不存在");
        return product;
    }

    private void applySorting(LambdaQueryWrapper<Product> wrapper, ProductListRequest request) {
        if ("price".equals(request.getSortField())) {
            wrapper.orderBy(true, "asc".equalsIgnoreCase(request.getSortDirection()), Product::getPrice);
        } else if ("saleCount".equals(request.getSortField())) {
            wrapper.orderBy(true, "asc".equalsIgnoreCase(request.getSortDirection()), Product::getSaleCount);
        } else {
            wrapper.orderByDesc(Product::getCreateTime);
        }
    }
}
