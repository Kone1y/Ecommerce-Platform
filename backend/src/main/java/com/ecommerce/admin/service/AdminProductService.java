package com.ecommerce.admin.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ecommerce.admin.dto.AdminProductQueryRequest;
import com.ecommerce.admin.dto.AdminProductRequest;
import com.ecommerce.admin.dto.AdminProductUpdateRequest;
import com.ecommerce.common.exception.BizException;
import com.ecommerce.product.entity.Product;
import com.ecommerce.product.entity.ProductSku;
import com.ecommerce.product.mapper.ProductMapper;
import com.ecommerce.product.mapper.ProductSkuMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AdminProductService {

    private final ProductMapper productMapper;
    private final ProductSkuMapper productSkuMapper;

    public Page<Product> listProducts(AdminProductQueryRequest request) {
        Page<Product> page = new Page<>(request.getPageNum(), request.getPageSize());
        LambdaQueryWrapper<Product> wrapper = new LambdaQueryWrapper<>();

        if (StringUtils.hasText(request.getName())) {
            wrapper.like(Product::getName, request.getName());
        }
        if (request.getCategoryId() != null) {
            wrapper.eq(Product::getCategoryId, request.getCategoryId());
        }
        if (request.getStatus() != null) {
            wrapper.eq(Product::getStatus, request.getStatus());
        }
        wrapper.orderByDesc(Product::getCreateTime);

        return productMapper.selectPage(page, wrapper);
    }

    @Transactional
    public Long createProduct(AdminProductRequest request) {
        Product product = new Product();
        product.setName(request.getName());
        product.setCategoryId(request.getCategoryId());
        product.setMainImage(request.getMainImage());
        product.setDescription(request.getDescription());
        product.setPrice(request.getPrice());
        product.setStatus(request.getStatus());
        product.setImages(request.getImages());
        productMapper.insert(product);

        if (request.getSkuList() != null && !request.getSkuList().isEmpty()) {
            saveSkus(product.getId(), request.getSkuList());
        }

        return product.getId();
    }

    @Transactional
    public void updateProduct(Long productId, AdminProductUpdateRequest request) {
        Product product = productMapper.selectById(productId);
        if (product == null) {
            throw new BizException(404, "商品不存在");
        }

        if (request.getName() != null) product.setName(request.getName());
        if (request.getCategoryId() != null) product.setCategoryId(request.getCategoryId());
        if (request.getMainImage() != null) product.setMainImage(request.getMainImage());
        if (request.getImages() != null) product.setImages(request.getImages());
        if (request.getDescription() != null) product.setDescription(request.getDescription());
        if (request.getPrice() != null) product.setPrice(request.getPrice());
        if (request.getStatus() != null) product.setStatus(request.getStatus());

        productMapper.updateById(product);

        if (request.getSkuList() != null) {
            productSkuMapper.delete(
                    new LambdaQueryWrapper<ProductSku>().eq(ProductSku::getProductId, productId)
            );
            saveSkus(productId, request.getSkuList());
        }
    }

    public void updateProductStatus(Long productId, Integer status) {
        Product product = productMapper.selectById(productId);
        if (product == null) {
            throw new BizException(404, "商品不存在");
        }
        product.setStatus(status);
        productMapper.updateById(product);
    }

    public void deleteProduct(Long productId) {
        Product product = productMapper.selectById(productId);
        if (product == null) {
            throw new BizException(404, "商品不存在");
        }
        productMapper.deleteById(productId);
        productSkuMapper.delete(
                new LambdaQueryWrapper<ProductSku>().eq(ProductSku::getProductId, productId)
        );
    }

    private void saveSkus(Long productId, List<AdminProductRequest.SkuDTO> skuList) {
        for (AdminProductRequest.SkuDTO skuDto : skuList) {
            ProductSku sku = new ProductSku();
            sku.setProductId(productId);
            sku.setSkuName(skuDto.getSkuName());
            sku.setPrice(skuDto.getPrice());
            sku.setStock(skuDto.getStock());
            productSkuMapper.insert(sku);
        }
    }
}
