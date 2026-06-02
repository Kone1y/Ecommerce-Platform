package com.ecommerce.product.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ecommerce.category.entity.Category;
import com.ecommerce.category.mapper.CategoryMapper;
import com.ecommerce.common.exception.BizException;
import com.ecommerce.common.result.PageResult;
import com.ecommerce.product.dto.ProductCreateRequest;
import com.ecommerce.product.dto.ProductDetailResponse;
import com.ecommerce.product.dto.ProductListRequest;
import com.ecommerce.product.dto.ProductUpdateRequest;
import com.ecommerce.product.dto.SkuItem;
import com.ecommerce.product.entity.Product;
import com.ecommerce.product.entity.ProductSku;
import com.ecommerce.product.mapper.ProductMapper;
import com.ecommerce.product.mapper.ProductSkuMapper;
import com.ecommerce.search.event.ProductChangeEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ProductService {

    private final ProductMapper productMapper;
    private final ProductSkuMapper productSkuMapper;
    private final CategoryMapper categoryMapper;
    private final ApplicationEventPublisher eventPublisher;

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

    // ==================== 后台管理接口 ====================

    @Transactional
    public Long createProduct(ProductCreateRequest request) {
        Category category = categoryMapper.selectById(request.getCategoryId());
        if (category == null) throw new BizException(400, "分类不存在");
        Product product = new Product();
        product.setName(request.getName());
        product.setDescription(request.getDescription());
        product.setCategoryId(request.getCategoryId());
        product.setMainImage(request.getMainImage());
        product.setImages(request.getImages());
        product.setPrice(request.getPrice());
        product.setStatus(1);
        product.setSaleCount(0);
        productMapper.insert(product);
        if (request.getSkuList() != null && !request.getSkuList().isEmpty()) {
            for (ProductCreateRequest.SkuCreateItem skuReq : request.getSkuList()) {
                ProductSku sku = new ProductSku();
                sku.setProductId(product.getId());
                sku.setSkuName(skuReq.getSkuName());
                sku.setPrice(skuReq.getPrice());
                sku.setStock(skuReq.getStock());
                sku.setAttributes(skuReq.getAttributes());
                productSkuMapper.insert(sku);
            }
        }
        eventPublisher.publishEvent(new ProductChangeEvent(this, ProductChangeEvent.ChangeType.CREATE, product.getId()));
        return product.getId();
    }

    @Transactional
    public void updateProduct(Long id, ProductUpdateRequest request) {
        Product product = getById(id);
        if (request.getName() != null) product.setName(request.getName());
        if (request.getDescription() != null) product.setDescription(request.getDescription());
        if (request.getCategoryId() != null) {
            Category category = categoryMapper.selectById(request.getCategoryId());
            if (category == null) throw new BizException(400, "分类不存在");
            product.setCategoryId(request.getCategoryId());
        }
        if (request.getMainImage() != null) product.setMainImage(request.getMainImage());
        if (request.getImages() != null) product.setImages(request.getImages());
        if (request.getPrice() != null) product.setPrice(request.getPrice());
        if (request.getStatus() != null) product.setStatus(request.getStatus());
        productMapper.updateById(product);
        if (request.getSkuList() != null) {
            productSkuMapper.delete(new LambdaQueryWrapper<ProductSku>().eq(ProductSku::getProductId, id));
            for (ProductCreateRequest.SkuCreateItem skuReq : request.getSkuList()) {
                ProductSku sku = new ProductSku();
                sku.setProductId(id);
                sku.setSkuName(skuReq.getSkuName());
                sku.setPrice(skuReq.getPrice());
                sku.setStock(skuReq.getStock());
                sku.setAttributes(skuReq.getAttributes());
                productSkuMapper.insert(sku);
            }
        }
        eventPublisher.publishEvent(new ProductChangeEvent(this, ProductChangeEvent.ChangeType.UPDATE, id));
    }

    @Transactional
    public void deleteProduct(Long id) {
        getById(id);
        productSkuMapper.delete(new LambdaQueryWrapper<ProductSku>().eq(ProductSku::getProductId, id));
        productMapper.deleteById(id);
        eventPublisher.publishEvent(new ProductChangeEvent(this, ProductChangeEvent.ChangeType.DELETE, id));
    }

    public void updateProductStatus(Long id, Integer status) {
        Product product = getById(id);
        product.setStatus(status);
        productMapper.updateById(product);
        eventPublisher.publishEvent(new ProductChangeEvent(this, ProductChangeEvent.ChangeType.UPDATE, id));
    }

    public PageResult<Product> listAllProducts(ProductListRequest request) {
        LambdaQueryWrapper<Product> wrapper = new LambdaQueryWrapper<>();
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
