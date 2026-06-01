package com.ecommerce.product.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ecommerce.common.exception.BizException;
import com.ecommerce.common.result.PageResult;
import com.ecommerce.product.dto.ProductCreateRequest;
import com.ecommerce.product.dto.ProductListRequest;
import com.ecommerce.product.dto.ProductUpdateRequest;
import com.ecommerce.product.entity.Product;
import com.ecommerce.product.entity.ProductSku;
import com.ecommerce.product.mapper.ProductMapper;
import com.ecommerce.product.mapper.ProductSkuMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class ProductServiceTest {

    @Autowired
    private ProductService productService;

    @Autowired
    private ProductMapper productMapper;

    @Autowired
    private ProductSkuMapper productSkuMapper;

    private static final String TEST_PREFIX = "test_product_";
    private static final Long TEST_CATEGORY_ID = 1L;

    @AfterEach
    void cleanup() {
        List<Product> products = productMapper.selectList(
                new LambdaQueryWrapper<Product>().likeRight(Product::getName, TEST_PREFIX)
        );
        for (Product product : products) {
            productSkuMapper.delete(new LambdaQueryWrapper<ProductSku>().eq(ProductSku::getProductId, product.getId()));
            productMapper.deleteById(product.getId());
        }
    }

    @Test
    void testCreateProduct() {
        ProductCreateRequest request = new ProductCreateRequest();
        request.setName(TEST_PREFIX + "测试手机");
        request.setDescription("一部测试手机");
        request.setCategoryId(TEST_CATEGORY_ID);
        request.setPrice(new BigDecimal("2999.00"));

        ProductCreateRequest.SkuCreateItem sku1 = new ProductCreateRequest.SkuCreateItem();
        sku1.setSkuName("黑色-128GB");
        sku1.setPrice(new BigDecimal("2999.00"));
        sku1.setStock(100);
        sku1.setAttributes(Map.of("颜色", "黑色", "存储", "128GB"));

        ProductCreateRequest.SkuCreateItem sku2 = new ProductCreateRequest.SkuCreateItem();
        sku2.setSkuName("白色-256GB");
        sku2.setPrice(new BigDecimal("3499.00"));
        sku2.setStock(50);
        sku2.setAttributes(Map.of("颜色", "白色", "存储", "256GB"));

        request.setSkuList(List.of(sku1, sku2));

        Long productId = productService.createProduct(request);
        assertNotNull(productId);

        Product product = productMapper.selectById(productId);
        assertEquals(TEST_PREFIX + "测试手机", product.getName());
        assertEquals(2, productSkuMapper.selectList(
                new LambdaQueryWrapper<ProductSku>().eq(ProductSku::getProductId, productId)
        ).size());
    }

    @Test
    void testListProducts() {
        ProductCreateRequest request = new ProductCreateRequest();
        request.setName(TEST_PREFIX + "列表测试商品");
        request.setCategoryId(TEST_CATEGORY_ID);
        request.setPrice(new BigDecimal("199.00"));
        productService.createProduct(request);

        PageResult<Product> result = productService.listProducts(new ProductListRequest());
        assertTrue(result.getTotal() > 0);
    }

    @Test
    void testGetProductDetail() {
        ProductCreateRequest request = new ProductCreateRequest();
        request.setName(TEST_PREFIX + "详情测试商品");
        request.setCategoryId(TEST_CATEGORY_ID);
        request.setPrice(new BigDecimal("999.00"));

        ProductCreateRequest.SkuCreateItem sku = new ProductCreateRequest.SkuCreateItem();
        sku.setSkuName("红色-M");
        sku.setPrice(new BigDecimal("999.00"));
        sku.setStock(200);
        sku.setAttributes(Map.of("颜色", "红色", "尺码", "M"));
        request.setSkuList(List.of(sku));

        Long productId = productService.createProduct(request);

        var detail = productService.getProductDetail(productId);
        assertEquals(TEST_PREFIX + "详情测试商品", detail.getName());
        assertNotNull(detail.getCategoryName());
        assertEquals(1, detail.getSkuList().size());
        assertEquals("红色-M", detail.getSkuList().get(0).getSkuName());
    }

    @Test
    void testGetProductDetailNotFound() {
        BizException ex = assertThrows(BizException.class, () -> productService.getProductDetail(999999L));
        assertEquals(404, ex.getCode());
    }

    @Test
    void testUpdateProduct() {
        ProductCreateRequest createReq = new ProductCreateRequest();
        createReq.setName(TEST_PREFIX + "更新测试商品");
        createReq.setCategoryId(TEST_CATEGORY_ID);
        createReq.setPrice(new BigDecimal("100.00"));
        Long productId = productService.createProduct(createReq);

        ProductUpdateRequest updateReq = new ProductUpdateRequest();
        updateReq.setName(TEST_PREFIX + "已更新商品");
        updateReq.setPrice(new BigDecimal("150.00"));
        productService.updateProduct(productId, updateReq);

        assertEquals(TEST_PREFIX + "已更新商品", productMapper.selectById(productId).getName());
    }

    @Test
    void testUpdateProductStatus() {
        ProductCreateRequest createReq = new ProductCreateRequest();
        createReq.setName(TEST_PREFIX + "状态测试商品");
        createReq.setCategoryId(TEST_CATEGORY_ID);
        createReq.setPrice(new BigDecimal("300.00"));
        Long productId = productService.createProduct(createReq);

        productService.updateProductStatus(productId, 0);
        assertEquals(0, productMapper.selectById(productId).getStatus());

        productService.updateProductStatus(productId, 1);
        assertEquals(1, productMapper.selectById(productId).getStatus());
    }

    @Test
    void testDeleteProduct() {
        ProductCreateRequest createReq = new ProductCreateRequest();
        createReq.setName(TEST_PREFIX + "删除测试商品");
        createReq.setCategoryId(TEST_CATEGORY_ID);
        createReq.setPrice(new BigDecimal("400.00"));

        ProductCreateRequest.SkuCreateItem sku = new ProductCreateRequest.SkuCreateItem();
        sku.setSkuName("绿色-S");
        sku.setPrice(new BigDecimal("400.00"));
        sku.setStock(10);
        createReq.setSkuList(List.of(sku));

        Long productId = productService.createProduct(createReq);
        productService.deleteProduct(productId);

        assertNull(productMapper.selectById(productId));
    }

    @Test
    void testListProductsByPriceRange() {
        ProductCreateRequest req = new ProductCreateRequest();
        req.setName(TEST_PREFIX + "价格测试商品");
        req.setCategoryId(TEST_CATEGORY_ID);
        req.setPrice(new BigDecimal("500.00"));
        productService.createProduct(req);

        ProductListRequest listReq = new ProductListRequest();
        listReq.setMinPrice(new BigDecimal("100.00"));
        listReq.setMaxPrice(new BigDecimal("600.00"));

        PageResult<Product> result = productService.listProducts(listReq);
        assertTrue(result.getRecords().stream()
                .allMatch(p -> p.getPrice().compareTo(new BigDecimal("100.00")) >= 0
                        && p.getPrice().compareTo(new BigDecimal("600.00")) <= 0));
    }
}
