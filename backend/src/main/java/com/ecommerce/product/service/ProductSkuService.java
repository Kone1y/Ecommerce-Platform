package com.ecommerce.product.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.ecommerce.product.entity.ProductSku;
import com.ecommerce.product.mapper.ProductSkuMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ProductSkuService {

    private final ProductSkuMapper productSkuMapper;

    public List<ProductSku> listByProductId(Long productId) {
        return productSkuMapper.selectList(
                new LambdaQueryWrapper<ProductSku>().eq(ProductSku::getProductId, productId)
        );
    }

    public ProductSku getById(Long skuId) {
        return productSkuMapper.selectById(skuId);
    }

    public ProductSku getByIdForUpdate(Long skuId) {
        return productSkuMapper.selectOne(
                new LambdaQueryWrapper<ProductSku>()
                        .eq(ProductSku::getId, skuId)
                        .last("FOR UPDATE")
        );
    }

    public int deductStock(Long skuId, int quantity) {
        return productSkuMapper.update(null,
                new LambdaUpdateWrapper<ProductSku>()
                        .eq(ProductSku::getId, skuId)
                        .ge(ProductSku::getStock, quantity)
                        .setSql("stock = stock - " + quantity)
        );
    }

    public void addStock(Long skuId, int quantity) {
        productSkuMapper.update(null,
                new LambdaUpdateWrapper<ProductSku>()
                        .eq(ProductSku::getId, skuId)
                        .setSql("stock = stock + " + quantity)
        );
    }

    public int getTotalStock(Long productId) {
        return listByProductId(productId).stream().mapToInt(ProductSku::getStock).sum();
    }
}
