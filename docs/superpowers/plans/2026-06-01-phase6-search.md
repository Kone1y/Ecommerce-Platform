# Phase 6: 搜索服务（Elasticsearch）Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 实现基于 Elasticsearch 的商品搜索服务，支持中文分词、搜索建议、多条件筛选。

**Architecture:** 使用 Spring Data Elasticsearch 操作 ES。商品 CRUD 时通过 Spring Event 同步到 ES。ik 分词器做中文分词。搜索建议使用 completion suggester。多条件查询使用 bool query。

**Tech Stack:** Spring Boot 3.2.5, Spring Data Elasticsearch 5.2.x, Elasticsearch 8.12.x, ik 分词器, Knife4j 4.4.0, Lombok, Maven

**Project Root:** `D:\AppCode\langchain\ecommerce-platform`
**Backend Root:** `D:\AppCode\langchain\ecommerce-platform\backend`
**Base Package:** `com.ecommerce`

---

## 文件结构总览

```
ecommerce-platform/
  docker-compose.yml                                         (Modify: add Elasticsearch)
  backend/
    pom.xml                                                  (Modify: add Spring Data ES dependency)
    src/main/resources/
      application.yml                                        (Modify: add ES config)
    src/main/java/com/ecommerce/
      common/config/
        ElasticsearchConfig.java                             (Create)
      search/
        document/
          ProductDocument.java                               (Create)
        repository/
          ProductEsRepository.java                           (Create)
        event/
          ProductChangeEvent.java                            (Create)
        listener/
          ProductChangeListener.java                         (Create)
        dto/
          SearchRequest.java                                 (Create)
          SearchResultVO.java                               (Create)
          SuggestVO.java                                     (Create)
        service/
          ProductSyncService.java                            (Create)
          SearchService.java                                 (Create)
        controller/
          SearchController.java                              (Create)
      product/service/
        ProductService.java                                  (Modify: publish events on CUD)
    src/test/java/com/ecommerce/search/
      service/SearchServiceTest.java                         (Create)
```

---

### Task 1: Docker Compose + Elasticsearch + Spring Data ES 配置

**Files:**
- Modify: `docker-compose.yml` (add Elasticsearch 8.x with ik plugin)
- Modify: `backend/pom.xml` (add spring-boot-starter-data-elasticsearch)
- Modify: `backend/src/main/resources/application.yml` (add ES config)
- Create: `backend/src/main/java/com/ecommerce/common/config/ElasticsearchConfig.java`

- [ ] **Step 1: 在 docker-compose.yml 添加 Elasticsearch 服务**

在 `redis` 服务之后、`volumes:` 之前添加 Elasticsearch 服务：

```yaml
  elasticsearch:
    image: elasticsearch:8.12.0
    container_name: ecommerce-elasticsearch
    environment:
      - discovery.type=single-node
      - xpack.security.enabled=false
      - ES_JAVA_OPTS=-Xms512m -Xmx512m
      - bootstrap.memory_lock=true
    ulimits:
      memlock:
        soft: -1
        hard: -1
    ports:
      - "9200:9200"
      - "9300:9300"
    volumes:
      - es-data:/usr/share/elasticsearch/data
      - ./es-plugins:/usr/share/elasticsearch/plugins
```

并在 `volumes:` 部分添加 `es-data:`。

完整的 `volumes:` 部分应为：

```yaml
volumes:
  mysql-data:
  redis-data:
  minio-data:
  es-data:
```

**重要说明：** ik 分词器通过挂载插件目录安装。需要先在项目根目录创建 `es-plugins/ik` 目录，并下载对应版本的 ik 分词器。

- [ ] **Step 2: 下载并安装 ik 分词器**

在项目根目录执行：

```bash
cd D:/AppCode/langchain/ecommerce-platform
mkdir -p es-plugins/ik
curl -L -o es-plugins/ik/elasticsearch-analysis-ik-8.12.0.zip https://github.com/infinilabs/analysis-ik/releases/download/v8.12.0/elasticsearch-analysis-ik-8.12.0.zip
cd es-plugins/ik
unzip elasticsearch-analysis-ik-8.12.0.zip
rm elasticsearch-analysis-ik-8.12.0.zip
cd ../../..
```

如果 GitHub 下载速度慢，可以手动从 https://github.com/infinilabs/analysis-ik/releases 下载 `elasticsearch-analysis-ik-8.12.0.zip` 并解压到 `es-plugins/ik/` 目录。

确保 `es-plugins/ik/` 目录下包含 `plugin-descriptor.properties` 等文件。

- [ ] **Step 3: 启动 Elasticsearch 容器**

```bash
cd D:/AppCode/langchain/ecommerce-platform
docker-compose up -d elasticsearch
```

等待 ES 启动完成（首次启动可能需要 30-60 秒）。

- [ ] **Step 4: 验证 ES 启动成功 + ik 插件安装**

```bash
# 检查 ES 是否正常运行
curl -s http://localhost:9200

# 检查 ik 插件是否安装
curl -s http://localhost:9200/_cat/plugins
```

Expected:
- `curl localhost:9200` 返回包含 `"version": "8.12.0"` 的 JSON。
- `curl localhost:9200/_cat/plugins` 返回包含 `analysis-ik` 的行。

- [ ] **Step 5: 在 pom.xml 添加 Spring Data Elasticsearch 依赖**

在 `<!-- Knife4j API Doc -->` 之前添加：

```xml
        <!-- Spring Data Elasticsearch -->
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-data-elasticsearch</artifactId>
        </dependency>
```

- [ ] **Step 6: 在 application.yml 添加 Elasticsearch 配置**

在 `spring:` 下的 `data:` 段中添加 elasticsearch 配置：

```yaml
spring:
  elasticsearch:
    uris: http://localhost:9200
    connection-timeout: 5s
    socket-timeout: 30s
```

完整的 `spring.data` 段应更新为：

```yaml
  data:
    redis:
      host: localhost
      port: 6379
      database: 0
    elasticsearch:
      uris: http://localhost:9200
      connection-timeout: 5s
      socket-timeout: 30s
```

- [ ] **Step 7: 创建 ElasticsearchConfig.java**

```java
package com.ecommerce.common.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.elasticsearch.repository.config.EnableElasticsearchRepositories;

@Configuration
@EnableElasticsearchRepositories(basePackages = "com.ecommerce.search.repository")
public class ElasticsearchConfig {
}
```

> **说明：** Spring Boot 3.2 自动配置已通过 `spring-boot-starter-data-elasticsearch` 注册了 `ElasticsearchClient`、`ElasticsearchRestTemplate` 等核心 Bean。此配置类仅用于显式指定 Repository 扫描包路径，确保 `ProductEsRepository` 被发现。`@EnableElasticsearchRepositories` 不是严格必需的（Spring Boot 自动配置已扫描主包下的 Repository），但显式声明更清晰。

- [ ] **Step 8: 验证编译通过**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn compile -q
```

Expected: 编译成功。

- [ ] **Step 9: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add docker-compose.yml backend/pom.xml backend/src/main/resources/application.yml
git add backend/src/main/java/com/ecommerce/common/config/ElasticsearchConfig.java
git commit -m "feat: add Elasticsearch 8.12 with ik plugin, Spring Data ES config"
```

---

### Task 2: ProductDocument 索引映射

**Files:**
- Create: `backend/src/main/java/com/ecommerce/search/document/ProductDocument.java`

- [ ] **Step 1: 创建 ProductDocument.java**

```java
package com.ecommerce.search.document;

import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.elasticsearch.annotations.*;
import org.springframework.data.elasticsearch.core.suggest.Completion;

import java.util.Date;
import java.util.List;

@Data
@Document(indexName = "products")
@Setting(settingPath = "/es-settings.json")
@Mapping(mappingPath = "/es-mappings.json")
public class ProductDocument {

    @Id
    private Long id;

    /**
     * 商品名称，使用 ik_max_word 分词器做最细粒度分词
     * 搜索时使用 ik_smart 做最粗粒度分词
     */
    @Field(type = FieldType.Text, analyzer = "ik_max_word", searchAnalyzer = "ik_smart")
    private String name;

    /**
     * 商品描述，使用 ik_max_word 分词器
     */
    @Field(type = FieldType.Text, analyzer = "ik_max_word", searchAnalyzer = "ik_smart")
    private String description;

    /** 分类ID */
    @Field(type = FieldType.Long)
    private Long categoryId;

    /** 分类名称 */
    @Field(type = FieldType.Keyword)
    private String categoryName;

    /** 主图URL */
    @Field(type = FieldType.Keyword)
    private String mainImage;

    /** 商品价格 */
    @Field(type = FieldType.Double)
    private Double price;

    /** 商品状态: 1-上架 0-下架 */
    @Field(type = FieldType.Integer)
    private Integer status;

    /** 销量 */
    @Field(type = FieldType.Integer)
    private Integer saleCount;

    /** SKU 名称列表（用于搜索 SKU 名称） */
    @Field(type = FieldType.Keyword)
    private List<String> skuNames;

    /** 创建时间 */
    @Field(type = FieldType.Date, format = DateFormat.date_hour_minute_second_millis, pattern = "yyyy-MM-dd'T'HH:mm:ss.SSS")
    private Date createdAt;

    /**
     * 搜索建议字段，使用 completion suggester
     * 用于搜索自动补全
     */
    @CompletionField(searchAnalyzer = "ik_smart")
    private Completion suggest;
}
```

- [ ] **Step 2: 创建索引映射文件 es-mappings.json**

在 `backend/src/main/resources/` 下创建 `es-mappings.json`：

```json
{
  "properties": {
    "id": {
      "type": "long"
    },
    "name": {
      "type": "text",
      "analyzer": "ik_max_word",
      "search_analyzer": "ik_smart"
    },
    "description": {
      "type": "text",
      "analyzer": "ik_max_word",
      "search_analyzer": "ik_smart"
    },
    "categoryId": {
      "type": "long"
    },
    "categoryName": {
      "type": "keyword"
    },
    "mainImage": {
      "type": "keyword"
    },
    "price": {
      "type": "double"
    },
    "status": {
      "type": "integer"
    },
    "saleCount": {
      "type": "integer"
    },
    "skuNames": {
      "type": "keyword"
    },
    "createdAt": {
      "type": "date",
      "format": "yyyy-MM-dd'T'HH:mm:ss.SSS||epoch_millis"
    },
    "suggest": {
      "type": "completion",
      "analyzer": "ik_smart",
      "search_analyzer": "ik_smart"
    }
  }
}
```

- [ ] **Step 3: 创建索引设置文件 es-settings.json**

在 `backend/src/main/resources/` 下创建 `es-settings.json`：

```json
{
  "number_of_shards": 1,
  "number_of_replicas": 0,
  "analysis": {
    "analyzer": {
      "ik_smart_analyzer": {
        "type": "custom",
        "tokenizer": "ik_smart"
      },
      "ik_max_word_analyzer": {
        "type": "custom",
        "tokenizer": "ik_max_word"
      }
    }
  }
}
```

> **说明：** ik 分词器本身已在 ES 中通过插件注册为 `ik_max_word` 和 `ik_smart`，settings 中的自定义 analyzer 仅作备用。实际字段映射中直接使用 `ik_max_word` 和 `ik_smart` 即可。

- [ ] **Step 4: 验证编译通过**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn compile -q
```

Expected: 编译成功。

- [ ] **Step 5: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add backend/src/main/java/com/ecommerce/search/document/ProductDocument.java
git add backend/src/main/resources/es-mappings.json
git add backend/src/main/resources/es-settings.json
git commit -m "feat: add ProductDocument with ik analyzer mapping and completion suggester"
```

---

### Task 3: ProductEsRepository

**Files:**
- Create: `backend/src/main/java/com/ecommerce/search/repository/ProductEsRepository.java`

- [ ] **Step 1: 创建 ProductEsRepository.java**

```java
package com.ecommerce.search.repository;

import com.ecommerce.search.document.ProductDocument;
import org.springframework.data.elasticsearch.repository.ElasticsearchRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ProductEsRepository extends ElasticsearchRepository<ProductDocument, Long> {

    /**
     * 根据分类ID查询商品
     */
    List<ProductDocument> findByCategoryId(Long categoryId);

    /**
     * 根据分类ID和价格区间查询
     */
    List<ProductDocument> findByCategoryIdAndPriceBetween(Long categoryId, Double minPrice, Double maxPrice);

    /**
     * 根据名称或描述查询（使用 ES 默认分词匹配）
     */
    List<ProductDocument> findByNameOrDescription(String name, String description);

    /**
     * 根据状态查询上架商品列表
     */
    List<ProductDocument> findByStatus(Integer status);
}
```

- [ ] **Step 2: 验证编译通过**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn compile -q
```

Expected: 编译成功。

- [ ] **Step 3: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add backend/src/main/java/com/ecommerce/search/repository/ProductEsRepository.java
git commit -m "feat: add ProductEsRepository with custom query methods"
```

---

### Task 4: 数据同步 — Spring Event + Listener

**Files:**
- Create: `backend/src/main/java/com/ecommerce/search/event/ProductChangeEvent.java`
- Create: `backend/src/main/java/com/ecommerce/search/listener/ProductChangeListener.java`
- Create: `backend/src/main/java/com/ecommerce/search/service/ProductSyncService.java`
- Modify: `backend/src/main/java/com/ecommerce/product/service/ProductService.java` (publish events)

- [ ] **Step 1: 创建 ProductChangeEvent.java**

```java
package com.ecommerce.search.event;

import lombok.Getter;
import org.springframework.context.ApplicationEvent;

/**
 * 商品变更事件，用于同步数据到 Elasticsearch
 */
@Getter
public class ProductChangeEvent extends ApplicationEvent {

    /** 变更类型 */
    private final ChangeType changeType;

    /** 商品ID */
    private final Long productId;

    public ProductChangeEvent(Object source, ChangeType changeType, Long productId) {
        super(source);
        this.changeType = changeType;
        this.productId = productId;
    }

    public enum ChangeType {
        CREATE,
        UPDATE,
        DELETE
    }
}
```

- [ ] **Step 2: 创建 ProductSyncService.java**

```java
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

    /**
     * 监听商品变更事件，异步同步到 ES
     */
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
            log.error("同步商品到ES失败: productId={}, error={}", productId, e.getMessage(), e);
        }
    }

    /**
     * 将单个商品同步到 ES
     */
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

    /**
     * 从 ES 中删除商品
     */
    public void deleteFromEs(Long productId) {
        productEsRepository.deleteById(productId);
        log.info("商品从ES中删除: productId={}", productId);
    }

    /**
     * 全量重建索引（管理后台使用）
     */
    public void rebuildIndex() {
        log.info("开始全量重建ES索引...");

        // 删除旧索引
        productEsRepository.deleteAll();

        // 查询所有商品
        List<Product> products = productMapper.selectList(null);

        // 批量转换并保存
        List<ProductDocument> documents = products.stream()
                .map(this::convertToDocument)
                .toList();
        productEsRepository.saveAll(documents);

        log.info("ES全量重建完成，共同步 {} 条商品", documents.size());
    }

    /**
     * 将 Product 实体转换为 ProductDocument
     */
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

        // 查询分类名称
        Category category = categoryMapper.selectById(product.getCategoryId());
        if (category != null) {
            document.setCategoryName(category.getName());
        }

        // 查询 SKU 名称列表
        List<ProductSku> skuList = productSkuMapper.selectList(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<ProductSku>()
                        .eq(ProductSku::getProductId, product.getId())
        );
        List<String> skuNames = skuList.stream()
                .map(ProductSku::getSkuName)
                .toList();
        document.setSkuNames(skuNames);

        // 构建搜索建议
        List<String> suggestInputs = new ArrayList<>();
        suggestInputs.add(product.getName());
        if (category != null) {
            suggestInputs.add(category.getName());
        }
        for (String skuName : skuNames) {
            suggestInputs.add(skuName);
        }

        org.springframework.data.elasticsearch.core.suggest.Completion suggest =
                new org.springframework.data.elasticsearch.core.suggest.Completion(suggestInputs);
        document.setSuggest(suggest);

        return document;
    }
}
```

- [ ] **Step 3: 在 ProductService 中发布事件**

修改 `ProductService.java`，添加 `ApplicationEventPublisher` 依赖并在 createProduct、updateProduct、deleteProduct 方法中发布事件。

首先在类中注入 `ApplicationEventPublisher`：

```java
    private final ApplicationEventPublisher eventPublisher;
```

然后在 `createProduct` 方法的末尾（`return product.getId()` 之前）添加：

```java
        // 发布商品创建事件，同步到 ES
        eventPublisher.publishEvent(new ProductChangeEvent(this, ProductChangeEvent.ChangeType.CREATE, product.getId()));
```

在 `updateProduct` 方法的末尾（`productMapper.updateById(product)` 之后）添加：

```java
        // 发布商品更新事件，同步到 ES
        eventPublisher.publishEvent(new ProductChangeEvent(this, ProductChangeEvent.ChangeType.UPDATE, id));
```

在 `deleteProduct` 方法的末尾（`productMapper.deleteById(id)` 之后）添加：

```java
        // 发布商品删除事件，从 ES 中移除
        eventPublisher.publishEvent(new ProductChangeEvent(this, ProductChangeEvent.ChangeType.DELETE, id));
```

确保添加以下 import：

```java
import com.ecommerce.search.event.ProductChangeEvent;
import org.springframework.context.ApplicationEventPublisher;
```

**完整的 ProductService.java 文件：**

```java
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

    // ==================== 前台接口 ====================

    /**
     * 商品分页列表（前台展示，只显示上架商品）
     */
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

    /**
     * 商品详情（前台展示，包含 SKU 列表）
     */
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
        if (category != null) {
            response.setCategoryName(category.getName());
        }

        List<ProductSku> skuList = productSkuMapper.selectList(
                new LambdaQueryWrapper<ProductSku>().eq(ProductSku::getProductId, id)
        );
        List<SkuItem> skuItems = skuList.stream()
                .map(sku -> new SkuItem(sku.getId(), sku.getSkuName(), sku.getPrice(), sku.getStock(), sku.getAttributes()))
                .toList();
        response.setSkuList(skuItems);

        return response;
    }

    // ==================== 后台管理接口 ====================

    /**
     * 创建商品（含 SKU）
     */
    @Transactional
    public Long createProduct(ProductCreateRequest request) {
        Category category = categoryMapper.selectById(request.getCategoryId());
        if (category == null) {
            throw new BizException(400, "分类不存在");
        }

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

        // 发布商品创建事件，同步到 ES
        eventPublisher.publishEvent(new ProductChangeEvent(this, ProductChangeEvent.ChangeType.CREATE, product.getId()));

        return product.getId();
    }

    /**
     * 更新商品（含 SKU）
     */
    @Transactional
    public void updateProduct(Long id, ProductUpdateRequest request) {
        Product product = getById(id);

        if (request.getName() != null) {
            product.setName(request.getName());
        }
        if (request.getDescription() != null) {
            product.setDescription(request.getDescription());
        }
        if (request.getCategoryId() != null) {
            Category category = categoryMapper.selectById(request.getCategoryId());
            if (category == null) {
                throw new BizException(400, "分类不存在");
            }
            product.setCategoryId(request.getCategoryId());
        }
        if (request.getMainImage() != null) {
            product.setMainImage(request.getMainImage());
        }
        if (request.getImages() != null) {
            product.setImages(request.getImages());
        }
        if (request.getPrice() != null) {
            product.setPrice(request.getPrice());
        }
        if (request.getStatus() != null) {
            product.setStatus(request.getStatus());
        }
        productMapper.updateById(product);

        if (request.getSkuList() != null) {
            productSkuMapper.delete(
                    new LambdaQueryWrapper<ProductSku>().eq(ProductSku::getProductId, id)
            );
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

        // 发布商品更新事件，同步到 ES
        eventPublisher.publishEvent(new ProductChangeEvent(this, ProductChangeEvent.ChangeType.UPDATE, id));
    }

    /**
     * 删除商品（同时删除 SKU）
     */
    @Transactional
    public void deleteProduct(Long id) {
        Product product = getById(id);
        productSkuMapper.delete(
                new LambdaQueryWrapper<ProductSku>().eq(ProductSku::getProductId, id)
        );
        productMapper.deleteById(id);

        // 发布商品删除事件，从 ES 中移除
        eventPublisher.publishEvent(new ProductChangeEvent(this, ProductChangeEvent.ChangeType.DELETE, id));
    }

    /**
     * 上架/下架商品
     */
    public void updateProductStatus(Long id, Integer status) {
        Product product = getById(id);
        product.setStatus(status);
        productMapper.updateById(product);

        // 发布商品更新事件，同步到 ES
        eventPublisher.publishEvent(new ProductChangeEvent(this, ProductChangeEvent.ChangeType.UPDATE, id));
    }

    /**
     * 获取商品列表（管理后台，包含所有状态）
     */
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

    // ==================== 内部方法 ====================

    /**
     * 根据ID获取商品（内部使用，不校验状态）
     */
    public Product getById(Long id) {
        Product product = productMapper.selectById(id);
        if (product == null) {
            throw new BizException(404, "商品不存在");
        }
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
```

- [ ] **Step 4: 启用异步支持**

在 `Application.java` 中添加 `@EnableAsync` 注解：

```java
package com.ecommerce;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@MapperScan("com.ecommerce.*.mapper")
@EnableAsync
public class Application {
    public static void main(String[] args) {
        SpringApplication.run(Application.class, args);
    }
}
```

- [ ] **Step 5: 验证编译通过**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn compile -q
```

Expected: 编译成功。

- [ ] **Step 6: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add backend/src/main/java/com/ecommerce/search/event/ProductChangeEvent.java
git add backend/src/main/java/com/ecommerce/search/service/ProductSyncService.java
git add backend/src/main/java/com/ecommerce/product/service/ProductService.java
git add backend/src/main/java/com/ecommerce/Application.java
git commit -m "feat: add ProductChangeEvent, ProductSyncService with async ES sync, and event publishing in ProductService"
```

---

### Task 5: SearchService — 全文搜索 + 搜索建议 + 多条件筛选

**Files:**
- Create: `backend/src/main/java/com/ecommerce/search/dto/SearchRequest.java`
- Create: `backend/src/main/java/com/ecommerce/search/dto/SearchResultVO.java`
- Create: `backend/src/main/java/com/ecommerce/search/dto/SuggestVO.java`
- Create: `backend/src/main/java/com/ecommerce/search/service/SearchService.java`

- [ ] **Step 1: 创建 SearchRequest.java**

```java
package com.ecommerce.search.dto;

import lombok.Data;

@Data
public class SearchRequest {

    /** 搜索关键词 */
    private String keyword;

    /** 分类ID */
    private Long categoryId;

    /** 最低价格 */
    private Double minPrice;

    /** 最高价格 */
    private Double maxPrice;

    /** 页码，从1开始 */
    private Integer page = 1;

    /** 每页条数 */
    private Integer size = 20;

    /** 排序字段: priceAsc, priceDesc, saleCountDesc, createTimeDesc */
    private String sort = "createTimeDesc";
}
```

- [ ] **Step 2: 创建 SearchResultVO.java**

```java
package com.ecommerce.search.dto;

import lombok.Data;

import java.util.Date;

@Data
public class SearchResultVO {

    private Long id;
    private String name;
    private String description;
    private Long categoryId;
    private String categoryName;
    private String mainImage;
    private Double price;
    private Integer saleCount;

    /** 搜索高亮名称（如果有） */
    private String highlightName;
}
```

- [ ] **Step 3: 创建 SuggestVO.java**

```java
package com.ecommerce.search.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SuggestVO {

    /** 建议文本 */
    private String text;

    /** 商品ID（如果有） */
    private Long productId;
}
```

- [ ] **Step 4: 创建 SearchService.java**

```java
package com.ecommerce.search.service;

import com.ecommerce.common.result.PageResult;
import com.ecommerce.search.document.ProductDocument;
import com.ecommerce.search.dto.SearchRequest;
import com.ecommerce.search.dto.SearchResultVO;
import com.ecommerce.search.dto.SuggestVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.elasticsearch.client.elc.NativeQuery;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.SearchHit;
import org.springframework.data.elasticsearch.core.SearchHits;
import org.springframework.data.elasticsearch.core.query.Query;
import org.springframework.stereotype.Service;

import co.elastic.clients.elasticsearch._types.query_dsl.BoolQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.QueryBuilders;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class SearchService {

    private final ElasticsearchOperations elasticsearchOperations;

    /**
     * 全文搜索（名称 + 描述），支持多条件筛选和分页
     *
     * @param request 搜索请求参数
     * @return 分页搜索结果
     */
    public PageResult<SearchResultVO> search(SearchRequest request) {
        // 构建 bool query
        BoolQuery.Builder boolBuilder = new BoolQuery.Builder();

        // 全文搜索条件（名称 + 描述）
        if (request.getKeyword() != null && !request.getKeyword().isBlank()) {
            boolBuilder.must(m -> m.multiMatch(mm -> mm
                    .fields("name^3", "description", "categoryName^2", "skuNames")
                    .query(request.getKeyword())
                    .type(co.elastic.clients.elasticsearch._types.TextQueryType.BestFields)
            ));
        }

        // 过滤条件：只显示上架商品
        boolBuilder.filter(f -> f.term(t -> t.field("status").value(1)));

        // 过滤条件：分类
        if (request.getCategoryId() != null) {
            boolBuilder.filter(f -> f.term(t -> t.field("categoryId").value(request.getCategoryId())));
        }

        // 过滤条件：价格区间
        if (request.getMinPrice() != null || request.getMaxPrice() != null) {
            boolBuilder.filter(f -> f.range(r -> {
                co.elastic.clients.elasticsearch._types.query_dsl.RangeQuery.Builder rangeBuilder =
                        new co.elastic.clients.elasticsearch._types.query_dsl.RangeQuery.Builder()
                                .field("price");
                if (request.getMinPrice() != null) {
                    rangeBuilder.gte(co.elastic.clients.json.JsonData.of(request.getMinPrice()));
                }
                if (request.getMaxPrice() != null) {
                    rangeBuilder.lte(co.elastic.clients.json.JsonData.of(request.getMaxPrice()));
                }
                return r.range(rangeBuilder.build());
            }));
        }

        // 构建排序
        Sort sort = buildSort(request.getSort());

        // 构建分页
        int pageIndex = Math.max(0, request.getPage() - 1);
        PageRequest pageRequest = PageRequest.of(pageIndex, request.getSize(), sort);

        // 构建高亮
        List<co.elastic.clients.elasticsearch._types.highlight.HighlightField> highlightFields = new ArrayList<>();
        highlightFields.add(co.elastic.clients.elasticsearch._types.highlight.HighlightField.of(hf -> hf
                .field("name")
                .preTags("<em>")
                .postTags("</em>")
                .numOfFragments(0)
        ));

        // 构建 NativeQuery
        NativeQuery query = NativeQuery.builder()
                .withQuery(q -> q.bool(boolBuilder.build()))
                .withPageable(pageRequest)
                .withHighlightQuery(hq -> hq
                        .fields(highlightFields)
                )
                .build();

        // 执行搜索
        SearchHits<ProductDocument> searchHits = elasticsearchOperations.search(query, ProductDocument.class);

        // 转换结果
        List<SearchResultVO> records = searchHits.getSearchHits().stream()
                .map(this::convertToSearchResultVO)
                .toList();

        return new PageResult<>(
                records,
                searchHits.getTotalHits(),
                (long) (pageIndex + 1),
                (long) request.getSize()
        );
    }

    /**
     * 搜索建议（使用 completion suggester）
     *
     * @param keyword 搜索关键词前缀
     * @return 最多 10 条建议
     */
    public List<SuggestVO> suggest(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return List.of();
        }

        // 构建 completion suggester 查询
        NativeQuery suggestQuery = NativeQuery.builder()
                .withSuggester(s -> s
                        .suggesters("product-suggest", sg -> sg
                                .prefix(prefix -> prefix.query(keyword))
                                .completion(cs -> cs
                                        .field("suggest")
                                        .size(10)
                                        .skipDuplicates(true)
                                        .analyzer("ik_smart")
                                )
                        )
                )
                .build();

        // 执行建议查询
        var suggestResponse = elasticsearchOperations.suggest(suggestQuery, ProductDocument.class);

        // 提取建议结果
        List<SuggestVO> suggestions = new ArrayList<>();
        var productSuggest = suggestResponse.getSuggestion("product-suggest");
        if (productSuggest != null) {
            for (var entry : productSuggest.getEntries()) {
                for (var option : entry.getOptions()) {
                    SuggestVO vo = new SuggestVO();
                    vo.setText(option.text());
                    suggestions.add(vo);
                }
            }
        }

        // 如果 completion suggester 没有结果，使用 prefix query 兜底
        if (suggestions.isEmpty()) {
            suggestions = fallbackPrefixSearch(keyword);
        }

        return suggestions;
    }

    /**
     * Prefix 查询兜底：当 completion suggester 无结果时使用
     */
    private List<SuggestVO> fallbackPrefixSearch(String keyword) {
        NativeQuery prefixQuery = NativeQuery.builder()
                .withQuery(q -> q
                        .bool(b -> b
                                .filter(f -> f.term(t -> t.field("status").value(1)))
                                .must(m -> m
                                        .prefix(p -> p.field("name").value(keyword))
                                )
                        )
                )
                .withPageable(PageRequest.of(0, 10))
                .build();

        SearchHits<ProductDocument> searchHits = elasticsearchOperations.search(prefixQuery, ProductDocument.class);

        return searchHits.getSearchHits().stream()
                .map(hit -> {
                    ProductDocument doc = hit.getContent();
                    return new SuggestVO(doc.getName(), doc.getId());
                })
                .toList();
    }

    /**
     * 构建排序
     */
    private Sort buildSort(String sortField) {
        return switch (sortField) {
            case "priceAsc" -> Sort.by(Sort.Direction.ASC, "price");
            case "priceDesc" -> Sort.by(Sort.Direction.DESC, "price");
            case "saleCountDesc" -> Sort.by(Sort.Direction.DESC, "saleCount");
            default -> Sort.by(Sort.Direction.DESC, "createdAt");
        };
    }

    /**
     * 将搜索命中结果转换为 VO
     */
    private SearchResultVO convertToSearchResultVO(SearchHit<ProductDocument> hit) {
        ProductDocument doc = hit.getContent();
        SearchResultVO vo = new SearchResultVO();
        vo.setId(doc.getId());
        vo.setName(doc.getName());
        vo.setDescription(doc.getDescription());
        vo.setCategoryId(doc.getCategoryId());
        vo.setCategoryName(doc.getCategoryName());
        vo.setMainImage(doc.getMainImage());
        vo.setPrice(doc.getPrice());
        vo.setSaleCount(doc.getSaleCount());

        // 提取高亮名称
        if (hit.getHighlightFields() != null && hit.getHighlightFields().containsKey("name")) {
            List<String> highlightName = hit.getHighlightFields().get("name");
            if (highlightName != null && !highlightName.isEmpty()) {
                vo.setHighlightName(highlightName.get(0));
            }
        }

        return vo;
    }
}
```

> **API 说明：**
> - `search()` 方法使用 `NativeQuery` 构建 ES 的 `bool query`，支持多条件组合（must + filter）。全文搜索在 `name`（权重 3）、`description`、`categoryName`（权重 2）和 `skuNames` 字段上使用 `multi_match` 的 `best_fields` 类型。
> - `suggest()` 方法使用 ES 的 `completion suggester`，基于 `ProductDocument.suggest` 字段做前缀匹配自动补全。如果没有结果则使用 `prefix query` 兜底。
> - 搜索结果包含 `<em>` 标签高亮。

- [ ] **Step 5: 验证编译通过**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn compile -q
```

Expected: 编译成功。

- [ ] **Step 6: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add backend/src/main/java/com/ecommerce/search/dto/
git add backend/src/main/java/com/ecommerce/search/service/SearchService.java
git commit -m "feat: add SearchService with full-text search, multi-condition filter, completion suggester, and highlight"
```

---

### Task 6: SearchController — 搜索 API 接口

**Files:**
- Create: `backend/src/main/java/com/ecommerce/search/controller/SearchController.java`

- [ ] **Step 1: 创建 SearchController.java**

```java
package com.ecommerce.search.controller;

import com.ecommerce.common.result.PageResult;
import com.ecommerce.common.result.Result;
import com.ecommerce.search.dto.SearchRequest;
import com.ecommerce.search.dto.SearchResultVO;
import com.ecommerce.search.dto.SuggestVO;
import com.ecommerce.search.service.ProductSyncService;
import com.ecommerce.search.service.SearchService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/search")
@RequiredArgsConstructor
@Tag(name = "搜索服务", description = "商品搜索与搜索建议")
public class SearchController {

    private final SearchService searchService;
    private final ProductSyncService productSyncService;

    /**
     * 商品全文搜索
     *
     * @param keyword    搜索关键词（可选）
     * @param page       页码，从1开始，默认1
     * @param size       每页条数，默认20
     * @param categoryId 分类ID（可选）
     * @param minPrice   最低价格（可选）
     * @param maxPrice   最高价格（可选）
     * @param sort       排序: priceAsc, priceDesc, saleCountDesc, createTimeDesc（默认）
     * @return 分页搜索结果
     */
    @GetMapping
    @Operation(summary = "商品搜索", description = "支持关键词搜索、分类筛选、价格区间、排序")
    public Result<PageResult<SearchResultVO>> search(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "20") Integer size,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) Double minPrice,
            @RequestParam(required = false) Double maxPrice,
            @RequestParam(defaultValue = "createTimeDesc") String sort
    ) {
        SearchRequest request = new SearchRequest();
        request.setKeyword(keyword);
        request.setPage(page);
        request.setSize(size);
        request.setCategoryId(categoryId);
        request.setMinPrice(minPrice);
        request.setMaxPrice(maxPrice);
        request.setSort(sort);

        return Result.success(searchService.search(request));
    }

    /**
     * 搜索建议
     *
     * @param keyword 搜索关键词前缀
     * @return 最多10条建议
     */
    @GetMapping("/suggest")
    @Operation(summary = "搜索建议", description = "输入关键词返回自动补全建议，最多10条")
    public Result<List<SuggestVO>> suggest(@RequestParam String keyword) {
        return Result.success(searchService.suggest(keyword));
    }

    /**
     * 全量重建ES索引（管理后台使用）
     */
    @PostMapping("/reindex")
    @Operation(summary = "重建搜索索引", description = "全量重建Elasticsearch商品索引（管理后台）")
    public Result<Void> reindex() {
        productSyncService.rebuildIndex();
        return Result.success();
    }
}
```

> **说明：**
> - `/api/search` 和 `/api/search/suggest` 的 GET 请求已在 SecurityConfig 中配置为 `permitAll()`（已有 `.requestMatchers(HttpMethod.GET, "/api/search/**").permitAll()`）。
> - `/api/search/reindex` 的 POST 请求需要 ADMIN 角色认证。但由于路径为 `/api/search/` 而非 `/api/admin/`，需要在 SecurityConfig 中添加保护或使用 `@PreAuthorize`。下面 Step 2 中添加 `@PreAuthorize` 保护。

- [ ] **Step 2: 为 reindex 端点添加权限保护**

在 `SearchController.java` 中为 `reindex` 方法添加 `@PreAuthorize` 注解：

```java
import org.springframework.security.access.prepost.PreAuthorize;
```

然后在 `reindex` 方法上添加注解：

```java
    @PostMapping("/reindex")
    @Operation(summary = "重建搜索索引", description = "全量重建Elasticsearch商品索引（管理后台）")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Void> reindex() {
        productSyncService.rebuildIndex();
        return Result.success();
    }
```

完整的 `reindex` 方法：

```java
    /**
     * 全量重建ES索引（管理后台使用）
     */
    @PostMapping("/reindex")
    @Operation(summary = "重建搜索索引", description = "全量重建Elasticsearch商品索引（管理后台）")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Void> reindex() {
        productSyncService.rebuildIndex();
        return Result.success();
    }
```

- [ ] **Step 3: 验证编译通过**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn compile -q
```

Expected: 编译成功。

- [ ] **Step 4: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add backend/src/main/java/com/ecommerce/search/controller/SearchController.java
git commit -m "feat: add SearchController with search, suggest, and admin reindex endpoints"
```

---

### Task 7: 验收测试

**Prerequisites:** Docker Compose 运行中（MySQL + Redis + MinIO + Elasticsearch），Spring Boot 应用已启动。

- [ ] **Step 1: 确认 Elasticsearch 容器运行正常**

```bash
curl -s http://localhost:9200/_cat/health?v
curl -s http://localhost:9200/_cat/plugins?v
```

Expected:
- health 显示 `yellow`（单节点模式正常，replicas 无法分配）。
- plugins 显示 `analysis-ik`。

- [ ] **Step 2: 启动 Spring Boot 应用**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn spring-boot:run -q &
sleep 15
```

Expected: 应用在 8080 端口启动成功，日志中无 ES 连接错误。

- [ ] **Step 3: 获取 ADMIN token**

```bash
# 注册用户
curl -s http://localhost:8080/api/auth/register -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"admin123"}'

# 更新为 ADMIN
docker exec ecommerce-mysql mysql -uroot -proot123456 -e "USE ecommerce; UPDATE user SET role='ADMIN' WHERE username='admin';"

# 登录
curl -s http://localhost:8080/api/auth/login -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"admin123"}'
```

```bash
export TOKEN="替换为上面返回的 accessToken"
```

- [ ] **Step 4: 创建测试商品数据**

```bash
# 商品1: iPhone 15 Pro
curl -s http://localhost:8080/api/admin/products -X POST \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d '{
    "name": "Apple iPhone 15 Pro Max 256GB",
    "description": "Apple 最新旗舰智能手机，搭载A17 Pro芯片，钛金属设计，超长续航",
    "categoryId": 8,
    "mainImage": "http://localhost:9000/ecommerce-public/iphone15.jpg",
    "price": 9999.00,
    "skuList": [
      {"skuName": "原色钛金属-256GB", "price": 9999.00, "stock": 100, "attributes": {"颜色": "原色钛金属", "存储": "256GB"}},
      {"skuName": "蓝色钛金属-512GB", "price": 10999.00, "stock": 50, "attributes": {"颜色": "蓝色钛金属", "存储": "512GB"}},
      {"skuName": "白色钛金属-1TB", "price": 12999.00, "stock": 20, "attributes": {"颜色": "白色钛金属", "存储": "1TB"}}
    ]
  }'

# 商品2: 入门级无线耳机
curl -s http://localhost:8080/api/admin/products -X POST \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d '{
    "name": "漫步者 W820NB 主动降噪无线蓝牙耳机",
    "description": "高品质主动降噪，40小时超长续航，支持LDAC高清编解码",
    "categoryId": 1,
    "mainImage": "http://localhost:9000/ecommerce-public/earphone.jpg",
    "price": 299.00,
    "skuList": [
      {"skuName": "黑色", "price": 299.00, "stock": 500, "attributes": {"颜色": "黑色"}},
      {"skuName": "白色", "price": 299.00, "stock": 300, "attributes": {"颜色": "白色"}}
    ]
  }'

# 商品3: 机械键盘
curl -s http://localhost:8080/api/admin/products -X POST \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d '{
    "name": "Cherry MX Board 3.0S 机械键盘",
    "description": "Cherry原厂轴体，全键无冲，PBT键帽，有线USB-C连接",
    "categoryId": 5,
    "mainImage": "http://localhost:9000/ecommerce-public/keyboard.jpg",
    "price": 699.00,
    "skuList": [
      {"skuName": "红轴", "price": 699.00, "stock": 200, "attributes": {"轴体": "红轴"}},
      {"skuName": "茶轴", "price": 699.00, "stock": 200, "attributes": {"轴体": "茶轴"}},
      {"skuName": "青轴", "price": 699.00, "stock": 200, "attributes": {"轴体": "青轴"}}
    ]
  }'
```

Expected: 三个商品创建成功，事件触发异步同步到 ES。等待 2-3 秒让异步同步完成。

- [ ] **Step 5: 测试全量重建索引**

```bash
curl -s http://localhost:8080/api/search/reindex -X POST \
  -H "Authorization: Bearer $TOKEN"
```

Expected: `{"code":200,"message":"success","data":null}`。

- [ ] **Step 6: 验证 ES 索引已创建并包含数据**

```bash
# 查看索引
curl -s http://localhost:9200/products/_count

# 查看映射
curl -s http://localhost:9200/products/_mapping | python -m json.tool
```

Expected: count 显示 3 条文档。mapping 中 name 和 description 字段使用 ik_max_word/analyzer 和 ik_smart/search_analyzer。suggest 字段类型为 completion。

- [ ] **Step 7: 测试关键词搜索**

```bash
curl -s "http://localhost:8080/api/search?keyword=手机" | python -m json.tool
```

Expected: 返回包含 iPhone 的搜索结果。`highlightName` 字段包含 `<em>手机</em>` 高亮。

- [ ] **Step 8: 测试中文分词搜索**

```bash
# 搜索 "降噪耳机"（应匹配 "主动降噪无线蓝牙耳机"）
curl -s "http://localhost:8080/api/search?keyword=降噪耳机" | python -m json.tool
```

Expected: 返回包含漫步者耳机的结果（ik 分词器能正确分词 "降噪" + "耳机"）。

- [ ] **Step 9: 测试分类筛选**

```bash
# 只搜索电脑分类（categoryId=5）
curl -s "http://localhost:8080/api/search?categoryId=5" | python -m json.tool
```

Expected: 只返回机械键盘（categoryId=5）。

- [ ] **Step 10: 测试价格区间筛选**

```bash
# 搜索价格在 200-500 之间的商品
curl -s "http://localhost:8080/api/search?minPrice=200&maxPrice=500" | python -m json.tool
```

Expected: 只返回漫步者耳机（价格 299）。

- [ ] **Step 11: 测试排序**

```bash
# 按价格升序
curl -s "http://localhost:8080/api/search?sort=priceAsc" | python -m json.tool

# 按销量降序
curl -s "http://localhost:8080/api/search?sort=saleCountDesc" | python -m json.tool
```

Expected:
- priceAsc: 耳机(299) -> 键盘(699) -> iPhone(9999)
- saleCountDesc: 按销量降序排列

- [ ] **Step 12: 测试分页**

```bash
curl -s "http://localhost:8080/api/search?page=1&size=2" | python -m json.tool
```

Expected: 返回 `current=1, size=2, total=3`，records 只有 2 条。

- [ ] **Step 13: 测试搜索建议**

```bash
curl -s "http://localhost:8080/api/search/suggest?keyword=iph" | python -m json.tool
```

Expected: 返回包含 "Apple iPhone 15 Pro Max 256GB" 的建议。

```bash
curl -s "http://localhost:8080/api/search/suggest?keyword=漫步者" | python -m json.tool
```

Expected: 返回包含漫步者耳机的建议。

```bash
curl -s "http://localhost:8080/api/search/suggest?keyword=红色" | python -m json.tool
```

Expected: 返回包含 "原色钛金属-256GB" 或 "红色" 相关的 SKU 名称建议。

- [ ] **Step 14: 测试组合条件搜索**

```bash
# 关键词 + 分类 + 价格区间 + 排序
curl -s "http://localhost:8080/api/search?keyword=蓝牙&categoryId=1&minPrice=100&maxPrice=500&sort=priceAsc" | python -m json.tool
```

Expected: 返回漫步者耳机（蓝牙 + 数码电子分类 + 价格 299 在 100-500 之间）。

- [ ] **Step 15: 测试搜索建议 - 空关键词**

```bash
curl -s "http://localhost:8080/api/search/suggest?keyword=" | python -m json.tool
```

Expected: 返回空列表 `[]`。

- [ ] **Step 16: 测试搜索建议 - 无匹配结果**

```bash
curl -s "http://localhost:8080/api/search/suggest?keyword=xyzabc123456" | python -m json.tool
```

Expected: 返回空列表 `[]`（或 prefix query 兜底结果）。

- [ ] **Step 17: 测试事件驱动的增量同步**

```bash
# 更新商品名称
curl -s "http://localhost:8080/api/admin/products/1" -X PUT \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d '{"name": "Apple iPhone 16 Pro Max 512GB 升级版"}'

# 等待 2-3 秒让异步同步完成
sleep 3

# 搜索更新后的名称
curl -s "http://localhost:8080/api/search?keyword=iPhone+16" | python -m json.tool
```

Expected: 搜索 "iPhone 16" 能找到更新后的商品。

- [ ] **Step 18: 测试删除后 ES 同步**

```bash
# 删除一个商品
curl -s "http://localhost:8080/api/admin/products/3" -X DELETE \
  -H "Authorization: Bearer $TOKEN"

# 等待 2-3 秒
sleep 3

# 验证 ES 中也已删除
curl -s "http://localhost:8080/api/search?keyword=键盘" | python -m json.tool
```

Expected: 搜索 "键盘" 返回空结果。

- [ ] **Step 19: 测试 Knife4j API 文档**

访问 `http://localhost:8080/doc.html`，确认以下接口已展示：
- SearchController: 商品搜索、搜索建议、重建索引

Expected: Swagger UI 页面正常显示搜索相关接口，参数描述完整。

- [ ] **Step 20: 清理测试数据（可选）**

```bash
docker exec ecommerce-mysql mysql -uroot -proot123456 -e "
  USE ecommerce;
  DELETE FROM product_sku WHERE product_id IN (SELECT id FROM product WHERE name LIKE '%test_product_%');
  DELETE FROM product WHERE name LIKE '%test_product_%';
"
```

- [ ] **Step 21: Commit（如有遗漏修改）**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add -A
git commit -m "chore: phase 6 search service acceptance testing complete"
```

---

## Phase 6 完成标志

- [ ] Elasticsearch 8.12 容器启动成功，ik 分词器插件安装
- [ ] Spring Data Elasticsearch 自动配置正确
- [ ] ProductDocument 映射正确（ik_max_word 分词 + ik_smart 搜索 + completion suggester）
- [ ] ProductEsRepository 创建，包含自定义查询方法
- [ ] 商品创建/更新/删除时通过 Spring Event 异步同步到 ES
- [ ] 全量重建索引接口可用
- [ ] 关键词全文搜索正常（名称 + 描述 + 分类名称 + SKU 名称）
- [ ] 搜索高亮正常（<em> 标签）
- [ ] 多条件筛选正常（分类、价格区间）
- [ ] 排序正常（价格升/降、销量降、时间降）
- [ ] 分页正常
- [ ] 搜索建议正常（completion suggester + prefix 兜底）
- [ ] 增量同步正常（创建/更新/删除后 ES 数据实时更新）
- [ ] SecurityConfig 保护搜索公开接口和管理接口
- [ ] Knife4j API 文档展示搜索接口
- [ ] curl 验收测试全部通过

## API 接口清单

| 方法 | 路径 | 说明 | 认证 |
|------|------|------|------|
| GET | /api/search | 商品搜索（关键词+分类+价格+排序+分页） | 公开 |
| GET | /api/search/suggest | 搜索建议（自动补全，最多10条） | 公开 |
| POST | /api/search/reindex | 重建ES索引 | ADMIN |

## 搜索参数说明

| 参数 | 类型 | 默认值 | 说明 |
|------|------|--------|------|
| keyword | String | - | 搜索关键词（在名称、描述、分类名、SKU名中搜索） |
| page | Integer | 1 | 页码，从1开始 |
| size | Integer | 20 | 每页条数 |
| categoryId | Long | - | 分类ID过滤 |
| minPrice | Double | - | 最低价格过滤 |
| maxPrice | Double | - | 最高价格过滤 |
| sort | String | createTimeDesc | 排序: priceAsc, priceDesc, saleCountDesc, createTimeDesc |

## 下一步

Phase 6 完成后，继续执行 **Phase 7**（如有）或进行系统联调测试。
