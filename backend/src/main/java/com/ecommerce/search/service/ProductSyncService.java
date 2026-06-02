package com.ecommerce.search.service;

import com.ecommerce.category.entity.Category;
import com.ecommerce.category.mapper.CategoryMapper;
import com.ecommerce.product.entity.Product;
import com.ecommerce.product.entity.ProductSku;
import com.ecommerce.product.mapper.ProductMapper;
import com.ecommerce.product.mapper.ProductSkuMapper;
import com.ecommerce.search.document.ProductDocument;
import com.ecommerce.search.event.ProductChangeEvent;
import com.ecommerce.search.repository.ProductEsRepository;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProductSyncService {

    private final ProductMapper productMapper;
    private final ProductSkuMapper productSkuMapper;
    private final CategoryMapper categoryMapper;
    private final ProductEsRepository productEsRepository;

    @Async
    @EventListener
    public void onProductChange(ProductChangeEvent event) {
        Long productId = event.getProductId();
        log.info("收到商品变更事件: type={}, productId={}", event.getChangeType(), productId);

        try {
            switch (event.getChangeType()) {
                case CREATE, UPDATE -> syncToEs(productId);
                case DELETE -> deleteFromEs(productId);
            }
        } catch (Exception e) {
            log.error("同步商品到ES失败: productId={}", productId, e);
        }
    }

    public void syncToEs(Long productId) {
        Product product = productMapper.selectById(productId);
        if (product == null) {
            log.warn("商品不存在，跳过ES同步: productId={}", productId);
            return;
        }

        ProductDocument document = convertToDocument(product);
        productEsRepository.save(document);
        log.info("商品同步到ES成功: productId={}", productId);
    }

    public void deleteFromEs(Long productId) {
        productEsRepository.deleteById(productId);
        log.info("商品从ES中删除: productId={}", productId);
    }

    public void rebuildIndex() {
        log.info("开始全量重建ES索引...");
        productEsRepository.deleteAll();

        List<Product> products = productMapper.selectList(null);
        List<ProductDocument> documents = products.stream()
                .map(this::convertToDocument)
                .toList();
        productEsRepository.saveAll(documents);

        log.info("ES全量重建完成，共同步 {} 条商品", documents.size());
    }

    private ProductDocument convertToDocument(Product product) {
        ProductDocument document = new ProductDocument();
        document.setId(product.getId());
        document.setName(product.getName());
        document.setDescription(product.getDescription());
        document.setCategoryId(product.getCategoryId());
        document.setMainImage(product.getMainImage());
        document.setPrice(product.getPrice().doubleValue());
        document.setStatus(product.getStatus());
        document.setSaleCount(product.getSaleCount());
        document.setCreatedAt(java.sql.Timestamp.valueOf(product.getCreateTime()));

        Category category = categoryMapper.selectById(product.getCategoryId());
        if (category != null) {
            document.setCategoryName(category.getName());
        }

        List<ProductSku> skuList = productSkuMapper.selectList(
                new LambdaQueryWrapper<ProductSku>().eq(ProductSku::getProductId, product.getId())
        );
        List<String> skuNames = skuList.stream().map(ProductSku::getSkuName).toList();
        document.setSkuNames(skuNames);

        List<String> suggestInputs = new ArrayList<>();
        suggestInputs.add(product.getName());
        if (category != null) {
            suggestInputs.add(category.getName());
        }
        suggestInputs.addAll(skuNames);

        org.springframework.data.elasticsearch.core.suggest.Completion suggest =
                new org.springframework.data.elasticsearch.core.suggest.Completion(suggestInputs);
        document.setSuggest(suggest);

        return document;
    }
}
