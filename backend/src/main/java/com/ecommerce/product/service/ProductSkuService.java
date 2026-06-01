package com.ecommerce.product.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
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

    public boolean deductStock(Long skuId, int quantity) {
        ProductSku sku = productSkuMapper.selectById(skuId);
        if (sku == null || sku.getStock() < quantity) return false;
        sku.setStock(sku.getStock() - quantity);
        productSkuMapper.updateById(sku);
        return true;
    }

    public void addStock(Long skuId, int quantity) {
        ProductSku sku = productSkuMapper.selectById(skuId);
        if (sku != null) {
            sku.setStock(sku.getStock() + quantity);
            productSkuMapper.updateById(sku);
        }
    }

    public int getTotalStock(Long productId) {
        return listByProductId(productId).stream().mapToInt(ProductSku::getStock).sum();
    }
}
