# Phase 2: 商品管理 (Product Management) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 实现完整的商品管理系统，包括多级分类、商品CRUD、SKU多规格管理和MinIO图片上传。

**Architecture:** MyBatis-Plus 做 ORM，MinIO 做对象存储（图片），RESTful API 设计。分类支持多级树形结构。商品与 SKU 一对多关系。图片上传通过 MinIO Java SDK 实现。

**Tech Stack:** Spring Boot 3.2.5, MyBatis-Plus 3.5.5, MinIO SDK 8.5.9, Knife4j 4.4.0, Lombok, Maven

**Project Root:** `D:\AppCode\langchain\ecommerce-platform`
**Backend Root:** `D:\AppCode\langchain\ecommerce-platform\backend`
**Base Package:** `com.ecommerce`

---

## File Structure

All new files created in this phase:

```
backend/
  pom.xml                                              (Modify: add MinIO dependency)
  src/main/resources/application.yml                   (Modify: add MinIO config)
  src/main/java/com/ecommerce/
    common/config/
      MinioConfig.java                                  (Create)
    common/service/
      MinioService.java                                  (Create)
    product/
      entity/
        Category.java                                   (Create)
        Product.java                                    (Create)
        ProductSku.java                                 (Create)
      mapper/
        CategoryMapper.java                             (Create)
        ProductMapper.java                              (Create)
        ProductSkuMapper.java                           (Create)
      dto/
        CategoryRequest.java                            (Create)
        CategoryTreeResponse.java                        (Create)
        ProductListRequest.java                         (Create)
        ProductDetailResponse.java                      (Create)
        ProductCreateRequest.java                       (Create)
        ProductUpdateRequest.java                       (Create)
        SkuItem.java                                    (Create)
      service/
        CategoryService.java                            (Create)
        ProductService.java                             (Create)
        ProductSkuService.java                           (Create)
      controller/
        CategoryController.java                          (Create)
        ProductController.java                           (Create)
        AdminProductController.java                     (Create)
    category/
      dto/
        CategoryRequest.java                            (Create)
        CategoryTreeResponse.java                        (Create)
      service/
        CategoryService.java                            (Create)
      controller/
        CategoryController.java                          (Create)
  src/test/java/com/ecommerce/
    product/service/
      CategoryServiceTest.java                           (Create)
      ProductServiceTest.java                             (Create)
docker-compose.yml                                       (Modify: add MinIO service)
sql/schema.sql                                           (Modify: append product tables)
```

---

### Task 1: 数据库扩展 — Add category, product, product_sku tables

**Files:**
- Modify: `ecommerce-platform/sql/schema.sql`
- Verify: via `docker exec`

- [ ] **Step 1: 在 schema.sql 末尾追加三张商品相关表**

在 `sql/schema.sql` 文件末尾追加以下 SQL：

```sql
-- =============================================
-- Phase 2: 商品管理相关表
-- =============================================

-- 商品分类表（支持多级树形结构）
CREATE TABLE IF NOT EXISTS `category` (
    `id` BIGINT PRIMARY KEY AUTO_INCREMENT,
    `parent_id` BIGINT DEFAULT 0 COMMENT '父分类ID，0表示顶级分类',
    `name` VARCHAR(50) NOT NULL COMMENT '分类名称',
    `icon` VARCHAR(255) COMMENT '分类图标URL',
    `sort` INT DEFAULT 0 COMMENT '排序值，越小越靠前',
    `status` TINYINT DEFAULT 1 COMMENT '1-启用 0-禁用',
    `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
    `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX `idx_parent_id` (`parent_id`),
    INDEX `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品分类表';

-- 商品表
CREATE TABLE IF NOT EXISTS `product` (
    `id` BIGINT PRIMARY KEY AUTO_INCREMENT,
    `name` VARCHAR(200) NOT NULL COMMENT '商品名称',
    `description` TEXT COMMENT '商品描述',
    `category_id` BIGINT NOT NULL COMMENT '分类ID',
    `main_image` VARCHAR(255) COMMENT '主图URL',
    `images` JSON COMMENT '轮播图列表，JSON数组',
    `price` DECIMAL(10,2) NOT NULL COMMENT '基础价格',
    `status` TINYINT DEFAULT 1 COMMENT '1-上架 0-下架',
    `sale_count` INT DEFAULT 0 COMMENT '销量',
    `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
    `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX `idx_category_id` (`category_id`),
    INDEX `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品表';

-- 商品SKU表（多规格）
CREATE TABLE IF NOT EXISTS `product_sku` (
    `id` BIGINT PRIMARY KEY AUTO_INCREMENT,
    `product_id` BIGINT NOT NULL COMMENT '商品ID',
    `sku_name` VARCHAR(100) NOT NULL COMMENT 'SKU名称，如"红色-XL"',
    `price` DECIMAL(10,2) NOT NULL COMMENT 'SKU价格',
    `stock` INT NOT NULL DEFAULT 0 COMMENT '库存数量',
    `attributes` JSON COMMENT '规格属性，如{"颜色":"红色","尺码":"XL"}',
    `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
    `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX `idx_product_id` (`product_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品SKU表';

-- 插入示例分类数据
INSERT IGNORE INTO `category` (`id`, `parent_id`, `name`, `icon`, `sort`, `status`) VALUES
(1, 0, '数码电子', NULL, 1, 1),
(2, 0, '服装鞋帽', NULL, 2, 1),
(3, 0, '食品饮料', NULL, 3, 1),
(4, 1, '手机', NULL, 1, 1),
(5, 1, '电脑', NULL, 2, 1),
(6, 2, '男装', NULL, 1, 1),
(7, 2, '女装', NULL, 2, 1),
(8, 4, '智能手机', NULL, 1, 1),
(9, 4, '功能手机', NULL, 2, 1);
```

- [ ] **Step 2: 执行 SQL 创建新表**

```bash
docker exec -i ecommerce-mysql mysql -uroot -proot123456 ecommerce < D:/AppCode/langchain/ecommerce-platform/sql/schema.sql
```

Expected: 无报错输出。

- [ ] **Step 3: 验证新表已创建**

```bash
docker exec ecommerce-mysql mysql -uroot -proot123456 -e "USE ecommerce; SHOW TABLES; SELECT COUNT(*) FROM category;"
```

Expected: 输出包含 `category`、`product`、`product_sku` 三张表，category 表有 9 条记录。

- [ ] **Step 4: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add sql/schema.sql
git commit -m "feat: add category, product, product_sku tables with sample data"
```

---

### Task 2: MinIO 配置 + MinioService

**Files:**
- Modify: `backend/pom.xml` (add MinIO dependency)
- Modify: `backend/src/main/resources/application.yml` (add MinIO config)
- Modify: `docker-compose.yml` (add MinIO service)
- Create: `backend/src/main/java/com/ecommerce/common/config/MinioConfig.java`
- Create: `backend/src/main/java/com/ecommerce/common/service/MinioService.java`

- [ ] **Step 1: 在 pom.xml 添加 MinIO 依赖**

在 `</dependencies>` 之前添加：

```xml
        <!-- MinIO -->
        <dependency>
            <groupId>io.minio</groupId>
            <artifactId>minio</artifactId>
            <version>8.5.9</version>
        </dependency>
```

- [ ] **Step 2: 在 application.yml 添加 MinIO 配置**

在文件末尾追加：

```yaml
minio:
  endpoint: http://localhost:9000
  access-key: minioadmin
  secret-key: minioadmin
  bucket: ecommerce-images
  public-bucket: ecommerce-public
```

- [ ] **Step 3: 在 docker-compose.yml 添加 MinIO 服务**

在 `redis` 服务之后、`volumes:` 之前添加：

```yaml
  minio:
    image: minio/minio:latest
    container_name: ecommerce-minio
    environment:
      MINIO_ROOT_USER: minioadmin
      MINIO_ROOT_PASSWORD: minioadmin
    ports:
      - "9000:9000"
      - "9001:9001"
    volumes:
      - minio-data:/data
    command: server /data --console-address ":9001"
```

并在 `volumes:` 部分添加 `minio-data:`。

完整的 `volumes:` 部分应为：

```yaml
volumes:
  mysql-data:
  redis-data:
  minio-data:
```

- [ ] **Step 4: 启动 MinIO 容器**

```bash
cd D:/AppCode/langchain/ecommerce-platform
docker-compose up -d minio
```

Expected: minio 容器启动成功。

- [ ] **Step 5: 创建 MinIO bucket（手动或通过启动时自动创建）**

```bash
# 安装 mc 客户端后执行（或通过 MinIO Console http://localhost:9001 手动创建）
docker exec ecommerce-minio mc alias set myminio http://localhost:9000 minioadmin minioadmin
docker exec ecommerce-minio mc mb myminio/ecommerce-images
docker exec ecommerce-minio mc mb myminio/ecommerce-public
docker exec ecommerce-minio mc anonymous set download myminio/ecommerce-public
```

Expected: 两个 bucket 创建成功，ecommerce-public 设置为公开下载。

- [ ] **Step 6: 创建 MinioConfig.java**

```java
package com.ecommerce.common.config;

import io.minio.MinioClient;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Data
@Configuration
@ConfigurationProperties(prefix = "minio")
public class MinioConfig {

    private String endpoint;
    private String accessKey;
    private String secretKey;
    private String bucket;
    private String publicBucket;

    @Bean
    public MinioClient minioClient() {
        return MinioClient.builder()
                .endpoint(endpoint)
                .credentials(accessKey, secretKey)
                .build();
    }
}
```

- [ ] **Step 7: 创建 MinioService.java**

```java
package com.ecommerce.common.service;

import com.ecommerce.common.config.MinioConfig;
import com.ecommerce.common.exception.BizException;
import io.minio.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class MinioService {

    private final MinioClient minioClient;
    private final MinioConfig minioConfig;

    /**
     * 上传文件到 MinIO
     *
     * @param file     上传的文件
     * @param dir      存储目录，如 "product" 或 "category"
     * @return 文件的访问 URL
     */
    public String upload(MultipartFile file, String dir) {
        try {
            String originalFilename = file.getOriginalFilename();
            String extension = originalFilename != null && originalFilename.contains(".")
                    ? originalFilename.substring(originalFilename.lastIndexOf("."))
                    : ".bin";

            // 生成唯一文件名: dir/yyyy/MM/dd/uuid.ext
            String datePath = LocalDate.now().toString().replace("-", "/");
            String objectName = dir + "/" + datePath + "/" + UUID.randomUUID() + extension;

            ensureBucketExists(minioConfig.getBucket());

            minioClient.putObject(PutObjectArgs.builder()
                    .bucket(minioConfig.getBucket())
                    .object(objectName)
                    .stream(file.getInputStream(), file.getSize(), -1)
                    .contentType(file.getContentType())
                    .build());

            log.info("文件上传成功: {}", objectName);
            return minioConfig.getEndpoint() + "/" + minioConfig.getBucket() + "/" + objectName;
        } catch (Exception e) {
            log.error("文件上传失败", e);
            throw new BizException(500, "文件上传失败: " + e.getMessage());
        }
    }

    /**
     * 删除 MinIO 中的文件
     *
     * @param fileUrl 文件的完整 URL
     */
    public void delete(String fileUrl) {
        try {
            if (fileUrl == null || !fileUrl.startsWith(minioConfig.getEndpoint())) {
                log.warn("无效的文件URL，跳过删除: {}", fileUrl);
                return;
            }

            // 从 URL 中提取 objectName: http://endpoint/bucket/objectName
            String prefix = minioConfig.getEndpoint() + "/" + minioConfig.getBucket() + "/";
            String objectName = fileUrl.substring(prefix.length());

            minioClient.removeObject(RemoveObjectArgs.builder()
                    .bucket(minioConfig.getBucket())
                    .object(objectName)
                    .build());

            log.info("文件删除成功: {}", objectName);
        } catch (Exception e) {
            log.error("文件删除失败", e);
            throw new BizException(500, "文件删除失败: " + e.getMessage());
        }
    }

    /**
     * 获取文件的预签名 URL（用于私有 bucket 的临时访问）
     *
     * @param fileUrl  文件的完整 URL
     * @param expires  过期时间（秒）
     * @return 预签名 URL
     */
    public String getPresignedUrl(String fileUrl, int expires) {
        try {
            String prefix = minioConfig.getEndpoint() + "/" + minioConfig.getBucket() + "/";
            String objectName = fileUrl.substring(prefix.length());

            return minioClient.getPresignedObjectUrl(GetPresignedObjectUrlArgs.builder()
                    .method(io.minio.http.Method.GET)
                    .bucket(minioConfig.getBucket())
                    .object(objectName)
                    .expiry(expires)
                    .build());
        } catch (Exception e) {
            log.error("获取预签名URL失败", e);
            throw new BizException(500, "获取预签名URL失败: " + e.getMessage());
        }
    }

    private void ensureBucketExists(String bucketName) throws Exception {
        boolean exists = minioClient.bucketExists(BucketExistsArgs.builder()
                .bucket(bucketName)
                .build());
        if (!exists) {
            minioClient.makeBucket(MakeBucketArgs.builder()
                    .bucket(bucketName)
                    .build());
            log.info("创建 MinIO bucket: {}", bucketName);
        }
    }
}
```

- [ ] **Step 8: 验证编译通过**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn compile -q
```

Expected: 编译成功。

- [ ] **Step 9: 验证 MinIO 连接（手动检查）**

访问 `http://localhost:9001`，使用 `minioadmin / minioadmin` 登录，确认 `ecommerce-images` 和 `ecommerce-public` bucket 存在。

- [ ] **Step 10: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add backend/pom.xml backend/src/main/resources/application.yml docker-compose.yml
git add backend/src/main/java/com/ecommerce/common/config/MinioConfig.java
git add backend/src/main/java/com/ecommerce/common/service/MinioService.java
git commit -m "feat: add MinIO config, service, and docker service for image storage"
```

---

### Task 3: 分类管理 — Category entity, mapper, service, controller

**Files:**
- Create: `backend/src/main/java/com/ecommerce/category/entity/Category.java`
- Create: `backend/src/main/java/com/ecommerce/category/mapper/CategoryMapper.java`
- Create: `backend/src/main/java/com/ecommerce/category/dto/CategoryRequest.java`
- Create: `backend/src/main/java/com/ecommerce/category/dto/CategoryTreeResponse.java`
- Create: `backend/src/main/java/com/ecommerce/category/service/CategoryService.java`
- Create: `backend/src/main/java/com/ecommerce/category/controller/CategoryController.java`

- [ ] **Step 1: 创建 Category.java**

```java
package com.ecommerce.category.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("category")
public class Category {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 父分类ID，0表示顶级分类 */
    private Long parentId;

    /** 分类名称 */
    private String name;

    /** 分类图标URL */
    private String icon;

    /** 排序值，越小越靠前 */
    private Integer sort;

    /** 1-启用 0-禁用 */
    private Integer status;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
```

- [ ] **Step 2: 创建 CategoryMapper.java**

```java
package com.ecommerce.category.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ecommerce.category.entity.Category;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface CategoryMapper extends BaseMapper<Category> {
}
```

- [ ] **Step 3: 创建 CategoryRequest.java**

```java
package com.ecommerce.category.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class CategoryRequest {

    @NotNull(message = "父分类ID不能为空")
    private Long parentId;

    @NotBlank(message = "分类名称不能为空")
    private String name;

    /** 分类图标URL */
    private String icon;

    /** 排序值 */
    private Integer sort;
}
```

- [ ] **Step 4: 创建 CategoryTreeResponse.java**

```java
package com.ecommerce.category.dto;

import lombok.Data;

import java.util.List;

@Data
public class CategoryTreeResponse {

    private Long id;
    private Long parentId;
    private String name;
    private String icon;
    private Integer sort;
    private List<CategoryTreeResponse> children;

    public CategoryTreeResponse() {
    }

    public CategoryTreeResponse(Long id, Long parentId, String name, String icon, Integer sort) {
        this.id = id;
        this.parentId = parentId;
        this.name = name;
        this.icon = icon;
        this.sort = sort;
        this.children = java.util.ArrayList.newArrayList(16);
    }
}
```

- [ ] **Step 5: 创建 CategoryService.java**

```java
package com.ecommerce.category.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ecommerce.category.dto.CategoryRequest;
import com.ecommerce.category.dto.CategoryTreeResponse;
import com.ecommerce.category.entity.Category;
import com.ecommerce.category.mapper.CategoryMapper;
import com.ecommerce.common.exception.BizException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CategoryService {

    private final CategoryMapper categoryMapper;

    /**
     * 获取分类树形结构
     */
    public List<CategoryTreeResponse> getTree() {
        // 查询所有启用状态的分类
        List<Category> allCategories = categoryMapper.selectList(
                new LambdaQueryWrapper<Category>()
                        .eq(Category::getStatus, 1)
                        .orderByAsc(Category::getSort)
                        .orderByAsc(Category::getId)
        );

        // 转换为 DTO
        List<CategoryTreeResponse> nodeList = allCategories.stream()
                .map(c -> new CategoryTreeResponse(c.getId(), c.getParentId(), c.getName(), c.getIcon(), c.getSort()))
                .toList();

        // 按 parentId 分组
        Map<Long, List<CategoryTreeResponse>> grouped = nodeList.stream()
                .collect(Collectors.groupingBy(CategoryTreeResponse::getParentId));

        // 构建树
        List<CategoryTreeResponse> tree = new ArrayList<>();
        for (CategoryTreeResponse node : nodeList) {
            if (node.getParentId() == 0L) {
                buildChildren(node, grouped);
                tree.add(node);
            }
        }

        return tree;
    }

    /**
     * 递归构建子节点
     */
    private void buildChildren(CategoryTreeResponse node, Map<Long, List<CategoryTreeResponse>> grouped) {
        List<CategoryTreeResponse> children = grouped.get(node.getId());
        if (children != null && !children.isEmpty()) {
            for (CategoryTreeResponse child : children) {
                buildChildren(child, grouped);
            }
            node.setChildren(children);
        }
    }

    /**
     * 获取所有分类（平铺列表，管理员用）
     */
    public List<Category> listAll() {
        return categoryMapper.selectList(
                new LambdaQueryWrapper<Category>()
                        .orderByAsc(Category::getSort)
                        .orderByAsc(Category::getId)
        );
    }

    /**
     * 根据ID获取分类
     */
    public Category getById(Long id) {
        Category category = categoryMapper.selectById(id);
        if (category == null) {
            throw new BizException(404, "分类不存在");
        }
        return category;
    }

    /**
     * 创建分类
     */
    public void create(CategoryRequest request) {
        Category category = new Category();
        category.setParentId(request.getParentId());
        category.setName(request.getName());
        category.setIcon(request.getIcon());
        category.setSort(request.getSort() != null ? request.getSort() : 0);
        category.setStatus(1);
        categoryMapper.insert(category);
    }

    /**
     * 更新分类
     */
    public void update(Long id, CategoryRequest request) {
        Category category = getById(id);
        category.setParentId(request.getParentId());
        category.setName(request.getName());
        category.setIcon(request.getIcon());
        if (request.getSort() != null) {
            category.setSort(request.getSort());
        }
        categoryMapper.updateById(category);
    }

    /**
     * 删除分类
     */
    public void delete(Long id) {
        Category category = getById(id);
        // 检查是否有子分类
        Long childCount = categoryMapper.selectCount(
                new LambdaQueryWrapper<Category>().eq(Category::getParentId, id)
        );
        if (childCount > 0) {
            throw new BizException(400, "该分类下有子分类，无法删除");
        }
        categoryMapper.deleteById(id);
    }

    /**
     * 启用/禁用分类
     */
    public void updateStatus(Long id, Integer status) {
        Category category = getById(id);
        category.setStatus(status);
        categoryMapper.updateById(category);
    }
}
```

- [ ] **Step 6: 创建 CategoryController.java**

```java
package com.ecommerce.category.controller;

import com.ecommerce.category.dto.CategoryRequest;
import com.ecommerce.category.dto.CategoryTreeResponse;
import com.ecommerce.category.entity.Category;
import com.ecommerce.category.service.CategoryService;
import com.ecommerce.common.result.Result;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/categories")
@RequiredArgsConstructor
public class CategoryController {

    private final CategoryService categoryService;

    /**
     * 公开接口：获取分类树形结构（无需认证）
     */
    @GetMapping("/tree")
    public Result<List<CategoryTreeResponse>> getTree() {
        return Result.success(categoryService.getTree());
    }

    /**
     * 管理接口：获取所有分类平铺列表
     */
    @GetMapping("/list")
    public Result<List<Category>> listAll() {
        return Result.success(categoryService.listAll());
    }

    /**
     * 管理接口：获取分类详情
     */
    @GetMapping("/{id}")
    public Result<Category> getById(@PathVariable Long id) {
        return Result.success(categoryService.getById(id));
    }

    /**
     * 管理接口：创建分类
     */
    @PostMapping
    public Result<Void> create(@Valid @RequestBody CategoryRequest request) {
        categoryService.create(request);
        return Result.success();
    }

    /**
     * 管理接口：更新分类
     */
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody CategoryRequest request) {
        categoryService.update(id, request);
        return Result.success();
    }

    /**
     * 管理接口：删除分类
     */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        categoryService.delete(id);
        return Result.success();
    }

    /**
     * 管理接口：更新分类状态
     */
    @PutMapping("/{id}/status")
    public Result<Void> updateStatus(@PathVariable Long id, @RequestParam Integer status) {
        categoryService.updateStatus(id, status);
        return Result.success();
    }
}
```

注意：`/api/categories/**` 的 GET 请求已在 SecurityConfig 中配置为 `permitAll()`。POST/PUT/DELETE 操作需要 ADMIN 角色认证，后续在 Task 6 中通过 Admin 路由或 `@PreAuthorize` 进行保护。当前先保持接口可访问，便于调试。

- [ ] **Step 7: 验证编译通过**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn compile -q
```

Expected: 编译成功。

- [ ] **Step 8: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add backend/src/main/java/com/ecommerce/category/
git commit -m "feat: add category entity, mapper, service, and controller with tree structure"
```

---

### Task 4: 商品管理 — Product entity, mapper, service, controller (public read APIs)

**Files:**
- Create: `backend/src/main/java/com/ecommerce/product/entity/Product.java`
- Create: `backend/src/main/java/com/ecommerce/product/mapper/ProductMapper.java`
- Create: `backend/src/main/java/com/ecommerce/product/dto/ProductListRequest.java`
- Create: `backend/src/main/java/com/ecommerce/product/dto/ProductDetailResponse.java`
- Create: `backend/src/main/java/com/ecommerce/product/service/ProductService.java`
- Create: `backend/src/main/java/com/ecommerce/product/controller/ProductController.java`

- [ ] **Step 1: 创建 Product.java**

```java
package com.ecommerce.product.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@TableName(value = "product", autoResultMap = true)
public class Product {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 商品名称 */
    private String name;

    /** 商品描述 */
    private String description;

    /** 分类ID */
    private Long categoryId;

    /** 主图URL */
    private String mainImage;

    /** 轮播图列表 */
    @TableField(typeHandler = JacksonTypeHandler.class)
    private List<String> images;

    /** 基础价格 */
    private BigDecimal price;

    /** 1-上架 0-下架 */
    private Integer status;

    /** 销量 */
    private Integer saleCount;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
```

- [ ] **Step 2: 创建 ProductMapper.java**

```java
package com.ecommerce.product.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ecommerce.product.entity.Product;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface ProductMapper extends BaseMapper<Product> {
}
```

- [ ] **Step 3: 创建 ProductListRequest.java**

```java
package com.ecommerce.product.dto;

import lombok.Data;
import java.math.BigDecimal;

@Data
public class ProductListRequest {

    /** 关键词搜索（商品名称模糊匹配） */
    private String keyword;

    /** 分类ID过滤 */
    private Long categoryId;

    /** 最低价格 */
    private BigDecimal minPrice;

    /** 最高价格 */
    private BigDecimal maxPrice;

    /** 页码，从1开始 */
    private Integer pageNum = 1;

    /** 每页条数 */
    private Integer pageSize = 10;

    /** 排序字段: price, saleCount, createTime */
    private String sortField = "createTime";

    /** 排序方向: asc, desc */
    private String sortDirection = "desc";
}
```

- [ ] **Step 4: 创建 ProductDetailResponse.java**

```java
package com.ecommerce.product.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class ProductDetailResponse {

    private Long id;
    private String name;
    private String description;
    private Long categoryId;
    private String categoryName;
    private String mainImage;
    private List<String> images;
    private BigDecimal price;
    private Integer status;
    private Integer saleCount;
    private LocalDateTime createTime;

    /** SKU 列表 */
    private List<SkuItem> skuList;

    @Data
    public static class SkuItem {
        private Long id;
        private String skuName;
        private BigDecimal price;
        private Integer stock;
        private Object attributes;

        public SkuItem() {
        }

        public SkuItem(Long id, String skuName, BigDecimal price, Integer stock, Object attributes) {
            this.id = id;
            this.skuName = skuName;
            this.price = price;
            this.stock = stock;
            this.attributes = attributes;
        }
    }
}
```

- [ ] **Step 5: 创建 SkuItem.java（独立文件，供多处引用）**

```java
package com.ecommerce.product.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class SkuItem {

    private Long id;
    private String skuName;
    private BigDecimal price;
    private Integer stock;
    private Object attributes;

    public SkuItem() {
    }

    public SkuItem(Long id, String skuName, BigDecimal price, Integer stock, Object attributes) {
        this.id = id;
        this.skuName = skuName;
        this.price = price;
        this.stock = stock;
        this.attributes = attributes;
    }
}
```

注意：`ProductDetailResponse` 中的内部 `SkuItem` 与独立的 `SkuItem.java` 是同一个结构。`ProductDetailResponse` 将使用独立的 `SkuItem` 类。修改 `ProductDetailResponse.java` 中的 skuList 字段类型为 `List<SkuItem>`（不是内部类），并删除内部类 `SkuItem`。

修订后的 `ProductDetailResponse.java`：

```java
package com.ecommerce.product.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class ProductDetailResponse {

    private Long id;
    private String name;
    private String description;
    private Long categoryId;
    private String categoryName;
    private String mainImage;
    private List<String> images;
    private BigDecimal price;
    private Integer status;
    private Integer saleCount;
    private LocalDateTime createTime;

    /** SKU 列表 */
    private List<SkuItem> skuList;
}
```

- [ ] **Step 6: 创建 ProductService.java**

```java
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

import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ProductService {

    private final ProductMapper productMapper;
    private final ProductSkuMapper productSkuMapper;
    private final CategoryMapper categoryMapper;

    /**
     * 商品分页列表（前台展示，只显示上架商品）
     */
    public PageResult<Product> listProducts(ProductListRequest request) {
        LambdaQueryWrapper<Product> wrapper = new LambdaQueryWrapper<>();

        // 只显示上架商品
        wrapper.eq(Product::getStatus, 1);

        // 关键词搜索
        if (request.getKeyword() != null && !request.getKeyword().isBlank()) {
            wrapper.like(Product::getName, request.getKeyword());
        }

        // 分类过滤
        if (request.getCategoryId() != null) {
            wrapper.eq(Product::getCategoryId, request.getCategoryId());
        }

        // 价格区间
        if (request.getMinPrice() != null) {
            wrapper.ge(Product::getPrice, request.getMinPrice());
        }
        if (request.getMaxPrice() != null) {
            wrapper.le(Product::getPrice, request.getMaxPrice());
        }

        // 排序
        if ("price".equals(request.getSortField())) {
            wrapper.orderBy(true, "asc".equalsIgnoreCase(request.getSortDirection()), Product::getPrice);
        } else if ("saleCount".equals(request.getSortField())) {
            wrapper.orderBy(true, "asc".equalsIgnoreCase(request.getSortDirection()), Product::getSaleCount);
        } else {
            wrapper.orderByDesc(Product::getCreateTime);
        }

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

        // 查询分类名称
        Category category = categoryMapper.selectById(product.getCategoryId());
        if (category != null) {
            response.setCategoryName(category.getName());
        }

        // 查询 SKU 列表
        List<ProductSku> skuList = productSkuMapper.selectList(
                new LambdaQueryWrapper<ProductSku>().eq(ProductSku::getProductId, id)
        );
        List<SkuItem> skuItems = skuList.stream()
                .map(sku -> new SkuItem(sku.getId(), sku.getSkuName(), sku.getPrice(), sku.getStock(), sku.getAttributes()))
                .toList();
        response.setSkuList(skuItems);

        return response;
    }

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
}
```

- [ ] **Step 7: 创建 ProductController.java（公开读接口）**

```java
package com.ecommerce.product.controller;

import com.ecommerce.common.result.PageResult;
import com.ecommerce.common.result.Result;
import com.ecommerce.product.dto.ProductDetailResponse;
import com.ecommerce.product.dto.ProductListRequest;
import com.ecommerce.product.entity.Product;
import com.ecommerce.product.service.ProductService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
public class ProductController {

    private final ProductService productService;

    /**
     * 商品分页列表（公开接口，无需认证）
     */
    @GetMapping
    public Result<PageResult<Product>> list(ProductListRequest request) {
        return Result.success(productService.listProducts(request));
    }

    /**
     * 商品详情（公开接口，无需认证）
     */
    @GetMapping("/{id}")
    public Result<ProductDetailResponse> detail(@PathVariable Long id) {
        return Result.success(productService.getProductDetail(id));
    }
}
```

注意：`/api/products/**` 的 GET 请求已在 SecurityConfig 中配置为 `permitAll()`。

- [ ] **Step 8: 验证编译通过**

此处编译会因 `ProductSku` 和 `ProductSkuMapper` 尚未创建而失败，这些将在 Task 5 中创建。暂时跳过编译验证，等 Task 5 完成后统一验证。

- [ ] **Step 9: Commit（暂存，待 Task 5 完成后合并提交）**

先不 commit，等 Task 5 完成后一起提交。

---

### Task 5: SKU 管理 — ProductSku entity, mapper, service + 编译验证

**Files:**
- Create: `backend/src/main/java/com/ecommerce/product/entity/ProductSku.java`
- Create: `backend/src/main/java/com/ecommerce/product/mapper/ProductSkuMapper.java`
- Create: `backend/src/main/java/com/ecommerce/product/service/ProductSkuService.java`
- Verify: Full compilation of product + sku modules

- [ ] **Step 1: 创建 ProductSku.java**

```java
package com.ecommerce.product.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;

@Data
@TableName(value = "product_sku", autoResultMap = true)
public class ProductSku {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 商品ID */
    private Long productId;

    /** SKU名称，如 "红色-XL" */
    private String skuName;

    /** SKU价格 */
    private BigDecimal price;

    /** 库存数量 */
    private Integer stock;

    /** 规格属性，如 {"颜色":"红色","尺码":"XL"} */
    @TableField(typeHandler = JacksonTypeHandler.class)
    private Map<String, String> attributes;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
```

- [ ] **Step 2: 创建 ProductSkuMapper.java**

```java
package com.ecommerce.product.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ecommerce.product.entity.ProductSku;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface ProductSkuMapper extends BaseMapper<ProductSku> {
}
```

- [ ] **Step 3: 创建 ProductSkuService.java**

```java
package com.ecommerce.product.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ecommerce.product.entity.ProductSku;
import com.ecommerce.product.mapper.ProductSkuMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ProductSkuService {

    private final ProductSkuMapper productSkuMapper;

    /**
     * 根据商品ID获取 SKU 列表
     */
    public List<ProductSku> listByProductId(Long productId) {
        return productSkuMapper.selectList(
                new LambdaQueryWrapper<ProductSku>()
                        .eq(ProductSku::getProductId, productId)
        );
    }

    /**
     * 根据ID获取SKU
     */
    public ProductSku getById(Long skuId) {
        return productSkuMapper.selectById(skuId);
    }

    /**
     * 批量保存 SKU（先删除旧 SKU，再批量插入新 SKU）
     */
    @Transactional
    public void batchSave(Long productId, List<ProductSku> skuList) {
        // 删除该商品的所有旧 SKU
        productSkuMapper.delete(
                new LambdaQueryWrapper<ProductSku>().eq(ProductSku::getProductId, productId)
        );

        // 批量插入新 SKU
        if (skuList != null && !skuList.isEmpty()) {
            for (ProductSku sku : skuList) {
                sku.setProductId(productId);
                productSkuMapper.insert(sku);
            }
        }
    }

    /**
     * 扣减 SKU 库存
     */
    public boolean deductStock(Long skuId, int quantity) {
        ProductSku sku = productSkuMapper.selectById(skuId);
        if (sku == null || sku.getStock() < quantity) {
            return false;
        }
        sku.setStock(sku.getStock() - quantity);
        productSkuMapper.updateById(sku);
        return true;
    }

    /**
     * 获取商品总库存
     */
    public int getTotalStock(Long productId) {
        List<ProductSku> skuList = listByProductId(productId);
        return skuList.stream().mapToInt(ProductSku::getStock).sum();
    }
}
```

- [ ] **Step 4: 验证 Task 4 + Task 5 全部编译通过**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn compile -q
```

Expected: 编译成功，无错误。

- [ ] **Step 5: Commit Task 4 + Task 5 一起提交**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add backend/src/main/java/com/ecommerce/product/
git commit -m "feat: add product/sku entities, mappers, services, and public product APIs"
```

---

### Task 6: 后台商品管理 — Admin product endpoints (CRUD + image upload)

**Files:**
- Create: `backend/src/main/java/com/ecommerce/product/dto/ProductCreateRequest.java`
- Create: `backend/src/main/java/com/ecommerce/product/dto/ProductUpdateRequest.java`
- Create: `backend/src/main/java/com/ecommerce/product/controller/AdminProductController.java`
- Modify: `backend/src/main/java/com/ecommerce/common/config/SecurityConfig.java` (add admin product path)

- [ ] **Step 1: 创建 ProductCreateRequest.java**

```java
package com.ecommerce.product.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Data
public class ProductCreateRequest {

    @NotBlank(message = "商品名称不能为空")
    private String name;

    private String description;

    @NotNull(message = "分类ID不能为空")
    private Long categoryId;

    /** 主图URL */
    private String mainImage;

    /** 轮播图列表 */
    private List<String> images;

    @NotNull(message = "商品价格不能为空")
    @Positive(message = "商品价格必须大于0")
    private BigDecimal price;

    /** SKU 列表 */
    private List<SkuCreateItem> skuList;

    @Data
    public static class SkuCreateItem {
        @NotBlank(message = "SKU名称不能为空")
        private String skuName;

        @NotNull(message = "SKU价格不能为空")
        @Positive(message = "SKU价格必须大于0")
        private BigDecimal price;

        @NotNull(message = "SKU库存不能为空")
        private Integer stock;

        /** 规格属性，如 {"颜色":"红色","尺码":"XL"} */
        private Map<String, String> attributes;
    }
}
```

- [ ] **Step 2: 创建 ProductUpdateRequest.java**

```java
package com.ecommerce.product.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Data
public class ProductUpdateRequest {

    private String name;
    private String description;
    private Long categoryId;
    private String mainImage;
    private List<String> images;
    private BigDecimal price;
    private Integer status;

    /** SKU 列表（传入则全量替换） */
    private List<ProductCreateRequest.SkuCreateItem> skuList;
}
```

- [ ] **Step 3: 更新 SecurityConfig — 确保 /api/admin/** 需要 ADMIN 角色**

当前 SecurityConfig 已有 `.requestMatchers("/api/admin/**").hasRole("ADMIN")`，无需修改。

但需要确认 CategoryController 的管理接口也受保护。当前 CategoryController 在 `/api/categories/` 路径下，POST/PUT/DELETE 请求需要认证但未限制为 ADMIN。为保持简单，Phase 2 中 Category 管理接口暂不强制 ADMIN（便于调试），后续 Phase 可添加 `@PreAuthorize("hasRole('ADMIN')")`。

AdminProductController 将放在 `/api/admin/products/` 路径下，已受 SecurityConfig 保护。

- [ ] **Step 4: 在 ProductService 中添加管理方法**

在 `ProductService.java` 中添加以下方法：

```java
    /**
     * 创建商品（含 SKU）
     */
    @Transactional
    public Long createProduct(ProductCreateRequest request) {
        // 验证分类存在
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

        // 保存 SKU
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

        // 如果传了 SKU 列表，全量替换
        if (request.getSkuList() != null) {
            // 删除旧 SKU
            productSkuMapper.delete(
                    new LambdaQueryWrapper<ProductSku>().eq(ProductSku::getProductId, id)
            );
            // 插入新 SKU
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
    }

    /**
     * 删除商品（同时删除 SKU 和 MinIO 图片）
     */
    @Transactional
    public void deleteProduct(Long id) {
        Product product = getById(id);

        // 删除 SKU
        productSkuMapper.delete(
                new LambdaQueryWrapper<ProductSku>().eq(ProductSku::getProductId, id)
        );

        // 删除商品
        productMapper.deleteById(id);

        // 注意：MinIO 图片删除可以在后续阶段添加，或者通过定时任务清理
    }

    /**
     * 上架/下架商品
     */
    public void updateProductStatus(Long id, Integer status) {
        Product product = getById(id);
        product.setStatus(status);
        productMapper.updateById(product);
    }

    /**
     * 获取商品列表（管理后台，包含所有状态）
     */
    public PageResult<Product> listAllProducts(ProductListRequest request) {
        LambdaQueryWrapper<Product> wrapper = new LambdaQueryWrapper<>();

        // 关键词搜索
        if (request.getKeyword() != null && !request.getKeyword().isBlank()) {
            wrapper.like(Product::getName, request.getKeyword());
        }

        // 分类过滤
        if (request.getCategoryId() != null) {
            wrapper.eq(Product::getCategoryId, request.getCategoryId());
        }

        // 价格区间
        if (request.getMinPrice() != null) {
            wrapper.ge(Product::getPrice, request.getMinPrice());
        }
        if (request.getMaxPrice() != null) {
            wrapper.le(Product::getPrice, request.getMaxPrice());
        }

        // 排序
        if ("price".equals(request.getSortField())) {
            wrapper.orderBy(true, "asc".equalsIgnoreCase(request.getSortDirection()), Product::getPrice);
        } else if ("saleCount".equals(request.getSortField())) {
            wrapper.orderBy(true, "asc".equalsIgnoreCase(request.getSortDirection()), Product::getSaleCount);
        } else {
            wrapper.orderByDesc(Product::getCreateTime);
        }

        Page<Product> page = new Page<>(request.getPageNum(), request.getPageSize());
        Page<Product> result = productMapper.selectPage(page, wrapper);

        return new PageResult<>(result.getRecords(), result.getTotal(), result.getCurrent(), result.getSize());
    }
```

完整的 ProductService.java 应为 Task 4 中的版本加上以上方法合并。

完整 ProductService.java 文件：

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
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ProductService {

    private final ProductMapper productMapper;
    private final ProductSkuMapper productSkuMapper;
    private final CategoryMapper categoryMapper;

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
    }

    /**
     * 上架/下架商品
     */
    public void updateProductStatus(Long id, Integer status) {
        Product product = getById(id);
        product.setStatus(status);
        productMapper.updateById(product);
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

- [ ] **Step 5: 创建 AdminProductController.java**

```java
package com.ecommerce.product.controller;

import com.ecommerce.common.result.PageResult;
import com.ecommerce.common.result.Result;
import com.ecommerce.common.service.MinioService;
import com.ecommerce.product.dto.ProductCreateRequest;
import com.ecommerce.product.dto.ProductDetailResponse;
import com.ecommerce.product.dto.ProductListRequest;
import com.ecommerce.product.dto.ProductUpdateRequest;
import com.ecommerce.product.entity.Product;
import com.ecommerce.product.service.ProductService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/admin/products")
@RequiredArgsConstructor
public class AdminProductController {

    private final ProductService productService;
    private final MinioService minioService;

    /**
     * 商品列表（管理后台，包含所有状态）
     */
    @GetMapping
    public Result<PageResult<Product>> list(ProductListRequest request) {
        return Result.success(productService.listAllProducts(request));
    }

    /**
     * 商品详情（管理后台，不受上架/下架状态限制）
     */
    @GetMapping("/{id}")
    public Result<ProductDetailResponse> detail(@PathVariable Long id) {
        Product product = productService.getById(id);
        ProductDetailResponse response = productService.getProductDetail(id);
        return Result.success(response);
    }

    /**
     * 创建商品
     */
    @PostMapping
    public Result<Long> create(@Valid @RequestBody ProductCreateRequest request) {
        Long productId = productService.createProduct(request);
        return Result.success(productId);
    }

    /**
     * 更新商品
     */
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody ProductUpdateRequest request) {
        productService.updateProduct(id, request);
        return Result.success();
    }

    /**
     * 删除商品
     */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        productService.deleteProduct(id);
        return Result.success();
    }

    /**
     * 上架/下架商品
     */
    @PutMapping("/{id}/status")
    public Result<Void> updateStatus(@PathVariable Long id, @RequestParam Integer status) {
        productService.updateProductStatus(id, status);
        return Result.success();
    }

    /**
     * 图片上传
     */
    @PostMapping("/upload")
    public Result<String> uploadImage(@RequestParam("file") MultipartFile file) {
        String url = minioService.upload(file, "product");
        return Result.success(url);
    }
}
```

注意：`AdminProductController` 路径为 `/api/admin/products/**`，已被 SecurityConfig 的 `.requestMatchers("/api/admin/**").hasRole("ADMIN")` 保护。

- [ ] **Step 6: 同时为分类管理添加 Admin 路由保护**

在 CategoryController 的管理接口上添加 `@PreAuthorize` 注解。更新 CategoryController.java 中的管理方法：

```java
package com.ecommerce.category.controller;

import com.ecommerce.category.dto.CategoryRequest;
import com.ecommerce.category.dto.CategoryTreeResponse;
import com.ecommerce.category.entity.Category;
import com.ecommerce.category.service.CategoryService;
import com.ecommerce.common.result.Result;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/categories")
@RequiredArgsConstructor
public class CategoryController {

    private final CategoryService categoryService;

    @GetMapping("/tree")
    public Result<List<CategoryTreeResponse>> getTree() {
        return Result.success(categoryService.getTree());
    }

    @GetMapping("/list")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<List<Category>> listAll() {
        return Result.success(categoryService.listAll());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Category> getById(@PathVariable Long id) {
        return Result.success(categoryService.getById(id));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Void> create(@Valid @RequestBody CategoryRequest request) {
        categoryService.create(request);
        return Result.success();
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody CategoryRequest request) {
        categoryService.update(id, request);
        return Result.success();
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Void> delete(@PathVariable Long id) {
        categoryService.delete(id);
        return Result.success();
    }

    @PutMapping("/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Void> updateStatus(@PathVariable Long id, @RequestParam Integer status) {
        categoryService.updateStatus(id, status);
        return Result.success();
    }
}
```

- [ ] **Step 7: 验证编译通过**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn compile -q
```

Expected: 编译成功。

- [ ] **Step 8: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add backend/src/main/java/com/ecommerce/product/
git add backend/src/main/java/com/ecommerce/category/controller/CategoryController.java
git commit -m "feat: add admin product CRUD, image upload, and category admin protection"
```

---

### Task 7: 单元测试 — CategoryService + ProductService tests

**Files:**
- Create: `backend/src/test/java/com/ecommerce/category/service/CategoryServiceTest.java`
- Create: `backend/src/test/java/com/ecommerce/product/service/ProductServiceTest.java`

- [ ] **Step 1: 创建 CategoryServiceTest.java**

```java
package com.ecommerce.category.service;

import com.ecommerce.category.dto.CategoryRequest;
import com.ecommerce.category.dto.CategoryTreeResponse;
import com.ecommerce.category.entity.Category;
import com.ecommerce.category.mapper.CategoryMapper;
import com.ecommerce.common.exception.BizException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class CategoryServiceTest {

    @Autowired
    private CategoryService categoryService;

    @Autowired
    private CategoryMapper categoryMapper;

    private static final String TEST_PREFIX = "test_cat_";

    @AfterEach
    void cleanup() {
        // 清理测试分类
        List<Category> categories = categoryMapper.selectList(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<Category>()
                        .likeRight(Category::getName, TEST_PREFIX)
        );
        for (Category cat : categories) {
            // 先删除子分类
            categoryMapper.delete(
                    new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<Category>()
                            .eq(Category::getParentId, cat.getId())
            );
            categoryMapper.deleteById(cat.getId());
        }
    }

    @Test
    void testGetTree() {
        // 创建测试分类
        CategoryRequest parent = new CategoryRequest();
        parent.setParentId(0L);
        parent.setName(TEST_PREFIX + "电子产品");
        parent.setSort(99);
        categoryService.create(parent);

        CategoryRequest child = new CategoryRequest();
        child.setParentId(1L); // 使用已存在的 "数码电子" 分类作为父级
        child.setName(TEST_PREFIX + "手机");
        child.setSort(99);
        categoryService.create(child);

        // 获取树形结构
        List<CategoryTreeResponse> tree = categoryService.getTree();
        assertNotNull(tree);
        assertTrue(tree.size() > 0);
    }

    @Test
    void testCreateCategory() {
        CategoryRequest request = new CategoryRequest();
        request.setParentId(0L);
        request.setName(TEST_PREFIX + "食品");
        request.setSort(50);

        categoryService.create(request);

        // 验证创建成功
        List<Category> all = categoryService.listAll();
        assertTrue(all.stream().anyMatch(c -> c.getName().equals(TEST_PREFIX + "食品")));
    }

    @Test
    void testUpdateCategory() {
        CategoryRequest request = new CategoryRequest();
        request.setParentId(0L);
        request.setName(TEST_PREFIX + "服装");
        request.setSort(10);
        categoryService.create(request);

        // 找到刚创建的分类
        Category created = categoryMapper.selectOne(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<Category>()
                        .eq(Category::getName, TEST_PREFIX + "服装")
        );
        assertNotNull(created);

        // 更新
        CategoryRequest update = new CategoryRequest();
        update.setParentId(0L);
        update.setName(TEST_PREFIX + "服饰");
        update.setSort(5);
        categoryService.update(created.getId(), update);

        // 验证更新
        Category updated = categoryMapper.selectById(created.getId());
        assertEquals(TEST_PREFIX + "服饰", updated.getName());
        assertEquals(5, updated.getSort());
    }

    @Test
    void testDeleteCategoryWithoutChildren() {
        CategoryRequest request = new CategoryRequest();
        request.setParentId(0L);
        request.setName(TEST_PREFIX + "临时分类");
        categoryService.create(request);

        Category created = categoryMapper.selectOne(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<Category>()
                        .eq(Category::getName, TEST_PREFIX + "临时分类")
        );
        assertNotNull(created);

        categoryService.delete(created.getId());

        Category deleted = categoryMapper.selectById(created.getId());
        assertNull(deleted);
    }

    @Test
    void testDeleteCategoryWithChildrenFails() {
        // 创建父分类
        CategoryRequest parent = new CategoryRequest();
        parent.setParentId(0L);
        parent.setName(TEST_PREFIX + "父分类");
        categoryService.create(parent);

        Category created = categoryMapper.selectOne(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<Category>()
                        .eq(Category::getName, TEST_PREFIX + "父分类")
        );
        assertNotNull(created);

        // 创建子分类
        CategoryRequest child = new CategoryRequest();
        child.setParentId(created.getId());
        child.setName(TEST_PREFIX + "子分类");
        categoryService.create(child);

        // 删除父分类应失败
        BizException ex = assertThrows(BizException.class, () -> categoryService.delete(created.getId()));
        assertEquals(400, ex.getCode());
        assertTrue(ex.getMessage().contains("子分类"));
    }

    @Test
    void testUpdateStatus() {
        CategoryRequest request = new CategoryRequest();
        request.setParentId(0L);
        request.setName(TEST_PREFIX + "状态测试");
        categoryService.create(request);

        Category created = categoryMapper.selectOne(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<Category>()
                        .eq(Category::getName, TEST_PREFIX + "状态测试")
        );
        assertNotNull(created);

        // 禁用
        categoryService.updateStatus(created.getId(), 0);
        Category disabled = categoryMapper.selectById(created.getId());
        assertEquals(0, disabled.getStatus());

        // 启用
        categoryService.updateStatus(created.getId(), 1);
        Category enabled = categoryMapper.selectById(created.getId());
        assertEquals(1, enabled.getStatus());
    }
}
```

- [ ] **Step 2: 创建 ProductServiceTest.java**

```java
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
    private static final Long TEST_CATEGORY_ID = 1L; // 数码电子

    @AfterEach
    void cleanup() {
        // 清理测试商品和 SKU
        List<Product> products = productMapper.selectList(
                new LambdaQueryWrapper<Product>()
                        .likeRight(Product::getName, TEST_PREFIX)
        );
        for (Product product : products) {
            productSkuMapper.delete(
                    new LambdaQueryWrapper<ProductSku>().eq(ProductSku::getProductId, product.getId())
            );
            productMapper.deleteById(product.getId());
        }
    }

    @Test
    void testCreateProduct() {
        ProductCreateRequest request = new ProductCreateRequest();
        request.setName(TEST_PREFIX + "测试手机");
        request.setDescription("一部测试手机");
        request.setCategoryId(TEST_CATEGORY_ID);
        request.setMainImage("http://example.com/main.jpg");
        request.setImages(List.of("http://example.com/1.jpg", "http://example.com/2.jpg"));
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

        // 验证商品
        Product product = productMapper.selectById(productId);
        assertNotNull(product);
        assertEquals(TEST_PREFIX + "测试手机", product.getName());
        assertEquals(new BigDecimal("2999.00"), product.getPrice());

        // 验证 SKU
        List<ProductSku> skuList = productSkuMapper.selectList(
                new LambdaQueryWrapper<ProductSku>().eq(ProductSku::getProductId, productId)
        );
        assertEquals(2, skuList.size());
    }

    @Test
    void testListProducts() {
        // 创建测试商品
        ProductCreateRequest request = new ProductCreateRequest();
        request.setName(TEST_PREFIX + "列表测试商品");
        request.setCategoryId(TEST_CATEGORY_ID);
        request.setPrice(new BigDecimal("199.00"));
        productService.createProduct(request);

        // 分页查询
        ProductListRequest listRequest = new ProductListRequest();
        listRequest.setPageNum(1);
        listRequest.setPageSize(10);

        PageResult<Product> result = productService.listProducts(listRequest);
        assertNotNull(result);
        assertTrue(result.getTotal() > 0);
    }

    @Test
    void testListProductsWithKeyword() {
        // 创建测试商品
        ProductCreateRequest request = new ProductCreateRequest();
        request.setName(TEST_PREFIX + "搜索测试商品");
        request.setCategoryId(TEST_CATEGORY_ID);
        request.setPrice(new BigDecimal("599.00"));
        productService.createProduct(request);

        // 关键词搜索
        ProductListRequest listRequest = new ProductListRequest();
        listRequest.setKeyword(TEST_PREFIX);
        listRequest.setPageNum(1);
        listRequest.setPageSize(10);

        PageResult<Product> result = productService.listProducts(listRequest);
        assertTrue(result.getRecords().stream()
                .anyMatch(p -> p.getName().contains(TEST_PREFIX)));
    }

    @Test
    void testGetProductDetail() {
        // 创建测试商品
        ProductCreateRequest request = new ProductCreateRequest();
        request.setName(TEST_PREFIX + "详情测试商品");
        request.setDescription("这是一个详情测试");
        request.setCategoryId(TEST_CATEGORY_ID);
        request.setPrice(new BigDecimal("999.00"));

        ProductCreateRequest.SkuCreateItem sku = new ProductCreateRequest.SkuCreateItem();
        sku.setSkuName("红色-M");
        sku.setPrice(new BigDecimal("999.00"));
        sku.setStock(200);
        sku.setAttributes(Map.of("颜色", "红色", "尺码", "M"));
        request.setSkuList(List.of(sku));

        Long productId = productService.createProduct(request);

        // 获取详情
        var detail = productService.getProductDetail(productId);
        assertNotNull(detail);
        assertEquals(TEST_PREFIX + "详情测试商品", detail.getName());
        assertEquals("数码电子", detail.getCategoryName());
        assertNotNull(detail.getSkuList());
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
        // 创建
        ProductCreateRequest createReq = new ProductCreateRequest();
        createReq.setName(TEST_PREFIX + "更新测试商品");
        createReq.setCategoryId(TEST_CATEGORY_ID);
        createReq.setPrice(new BigDecimal("100.00"));
        Long productId = productService.createProduct(createReq);

        // 更新
        ProductUpdateRequest updateReq = new ProductUpdateRequest();
        updateReq.setName(TEST_PREFIX + "已更新商品");
        updateReq.setPrice(new BigDecimal("150.00"));

        productService.updateProduct(productId, updateReq);

        // 验证
        Product updated = productMapper.selectById(productId);
        assertEquals(TEST_PREFIX + "已更新商品", updated.getName());
        assertEquals(new BigDecimal("150.00"), updated.getPrice());
    }

    @Test
    void testUpdateProductWithNewSku() {
        // 创建（无 SKU）
        ProductCreateRequest createReq = new ProductCreateRequest();
        createReq.setName(TEST_PREFIX + "SKU更新测试");
        createReq.setCategoryId(TEST_CATEGORY_ID);
        createReq.setPrice(new BigDecimal("200.00"));
        Long productId = productService.createProduct(createReq);

        // 更新（添加 SKU）
        ProductUpdateRequest updateReq = new ProductUpdateRequest();
        ProductCreateRequest.SkuCreateItem sku = new ProductCreateRequest.SkuCreateItem();
        sku.setSkuName("蓝色-L");
        sku.setPrice(new BigDecimal("200.00"));
        sku.setStock(300);
        sku.setAttributes(Map.of("颜色", "蓝色", "尺码", "L"));
        updateReq.setSkuList(List.of(sku));

        productService.updateProduct(productId, updateReq);

        List<ProductSku> skuList = productSkuMapper.selectList(
                new LambdaQueryWrapper<ProductSku>().eq(ProductSku::getProductId, productId)
        );
        assertEquals(1, skuList.size());
        assertEquals("蓝色-L", skuList.get(0).getSkuName());
    }

    @Test
    void testUpdateProductStatus() {
        ProductCreateRequest createReq = new ProductCreateRequest();
        createReq.setName(TEST_PREFIX + "状态测试商品");
        createReq.setCategoryId(TEST_CATEGORY_ID);
        createReq.setPrice(new BigDecimal("300.00"));
        Long productId = productService.createProduct(createReq);

        // 下架
        productService.updateProductStatus(productId, 0);
        Product product = productMapper.selectById(productId);
        assertEquals(0, product.getStatus());

        // 上架
        productService.updateProductStatus(productId, 1);
        product = productMapper.selectById(productId);
        assertEquals(1, product.getStatus());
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

        // 删除
        productService.deleteProduct(productId);

        // 验证
        assertNull(productMapper.selectById(productId));
        List<ProductSku> skuList = productSkuMapper.selectList(
                new LambdaQueryWrapper<ProductSku>().eq(ProductSku::getProductId, productId)
        );
        assertTrue(skuList.isEmpty());
    }

    @Test
    void testListProductsByCategory() {
        // 创建两个分类为1的商品
        for (int i = 1; i <= 2; i++) {
            ProductCreateRequest req = new ProductCreateRequest();
            req.setName(TEST_PREFIX + "分类测试商品" + i);
            req.setCategoryId(1L);
            req.setPrice(new BigDecimal("100.00"));
            productService.createProduct(req);
        }

        ProductListRequest listReq = new ProductListRequest();
        listReq.setCategoryId(1L);
        listReq.setPageNum(1);
        listReq.setPageSize(10);

        PageResult<Product> result = productService.listProducts(listReq);
        assertTrue(result.getTotal() >= 2);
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
        listReq.setPageNum(1);
        listReq.setPageSize(10);

        PageResult<Product> result = productService.listProducts(listReq);
        assertTrue(result.getRecords().stream()
                .allMatch(p -> p.getPrice().compareTo(new BigDecimal("100.00")) >= 0
                        && p.getPrice().compareTo(new BigDecimal("600.00")) <= 0));
    }
}
```

- [ ] **Step 3: 运行分类测试**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn test -Dtest=CategoryServiceTest -q
```

Expected: 全部测试通过。

- [ ] **Step 4: 运行商品测试**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn test -Dtest=ProductServiceTest -q
```

Expected: 全部测试通过。

- [ ] **Step 5: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add backend/src/test/java/com/ecommerce/category/
git add backend/src/test/java/com/ecommerce/product/
git commit -m "test: add CategoryService and ProductService unit tests"
```

---

### Task 8: 验收测试 — Acceptance tests with curl

**Prerequisites:** Docker Compose 运行中（MySQL + Redis + MinIO），Spring Boot 应用已启动。

- [ ] **Step 1: 启动应用**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn spring-boot:run -q &
sleep 15
```

Expected: 应用在 8080 端口启动成功。

- [ ] **Step 2: 登录获取 ADMIN token**

首先确保数据库中有一个 ADMIN 用户。如果 Phase 1 测试已创建，可以直接使用。否则手动创建：

```bash
# 注册一个测试管理员（需要先通过 SQL 设置角色为 ADMIN）
docker exec ecommerce-mysql mysql -uroot -proot123456 -e "
  USE ecommerce;
  INSERT INTO user (username, password_hash, nickname, role, status) VALUES
    ('admin', '\$2a\$10\$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', '管理员', 'ADMIN', 1)
  ON DUPLICATE KEY UPDATE role='ADMIN';
"
```

注意：上面的 password_hash 是 `admin123` 的 BCrypt hash。如果不同环境 hash 不同，需要先通过 register API 注册后手动更新 role。

```bash
# 注册用户
curl -s http://localhost:8080/api/auth/register -H "Content-Type: application/json" \
  -d '{"username":"admin2","password":"admin123"}'

# 更新为 ADMIN
docker exec ecommerce-mysql mysql -uroot -proot123456 -e "USE ecommerce; UPDATE user SET role='ADMIN' WHERE username='admin2';"

# 登录
curl -s http://localhost:8080/api/auth/login -H "Content-Type: application/json" \
  -d '{"username":"admin2","password":"admin123"}'
```

Expected: 返回包含 accessToken 的 JSON。

```bash
# 保存 token
export TOKEN="替换为上面返回的 accessToken"
```

- [ ] **Step 3: 测试分类树形接口**

```bash
# 获取分类树
curl -s http://localhost:8080/api/categories/tree | python -m json.tool
```

Expected: 返回树形结构 JSON，包含 `数码电子 > 手机 > 智能手机/功能手机` 等层级。

- [ ] **Step 4: 测试创建分类**

```bash
curl -s http://localhost:8080/api/categories -X POST \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d '{"parentId":1,"name":"平板电脑","sort":3}'
```

Expected: `{"code":200,"message":"success"}`。

- [ ] **Step 5: 测试商品列表（公开）**

```bash
# 无需 token，直接访问
curl -s "http://localhost:8080/api/products?pageNum=1&pageSize=5" | python -m json.tool
```

Expected: 返回分页商品列表。

- [ ] **Step 6: 测试关键词搜索**

```bash
curl -s "http://localhost:8080/api/products?keyword=手机&pageNum=1&pageSize=5" | python -m json.tool
```

Expected: 返回包含"手机"关键字的商品列表（暂为空，因未创建商品）。

- [ ] **Step 7: 测试创建商品（管理后台）**

```bash
curl -s http://localhost:8080/api/admin/products -X POST \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d '{
    "name": "iPhone 15 Pro",
    "description": "Apple 最新旗舰手机",
    "categoryId": 8,
    "mainImage": "http://localhost:9000/ecommerce-images/product/iphone-main.jpg",
    "images": [
      "http://localhost:9000/ecommerce-images/product/iphone-1.jpg",
      "http://localhost:9000/ecommerce-images/product/iphone-2.jpg"
    ],
    "price": 8999.00,
    "skuList": [
      {
        "skuName": "原色钛金属-256GB",
        "price": 8999.00,
        "stock": 500,
        "attributes": {"颜色": "原色钛金属", "存储": "256GB"}
      },
      {
        "skuName": "蓝色钛金属-512GB",
        "price": 10999.00,
        "stock": 300,
        "attributes": {"颜色": "蓝色钛金属", "存储": "512GB"}
      },
      {
        "skuName": "白色钛金属-1TB",
        "price": 12999.00,
        "stock": 100,
        "attributes": {"颜色": "白色钛金属", "存储": "1TB"}
      }
    ]
  }' | python -m json.tool
```

Expected: 返回 `{"code":200,"data":<productId>}`。

```bash
# 保存商品ID
export PRODUCT_ID="替换为上面返回的 data"
```

- [ ] **Step 8: 测试商品详情（公开）**

```bash
curl -s "http://localhost:8080/api/products/$PRODUCT_ID" | python -m json.tool
```

Expected: 返回完整的商品详情 JSON，包含：
- 商品基本信息（名称、描述、分类、价格等）
- `categoryName`: "智能手机"
- `skuList`: 包含 3 个 SKU 项，每个包含 `skuName`、`price`、`stock`、`attributes`

- [ ] **Step 9: 测试商品更新**

```bash
curl -s "http://localhost:8080/api/admin/products/$PRODUCT_ID" -X PUT \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d '{"name": "iPhone 15 Pro Max", "price": 9999.00}'
```

Expected: `{"code":200,"message":"success"}`。

- [ ] **Step 10: 测试商品下架**

```bash
curl -s "http://localhost:8080/api/admin/products/$PRODUCT_ID/status?status=0" -X PUT \
  -H "Authorization: Bearer $TOKEN"
```

Expected: `{"code":200,"message":"success"}`。

验证下架后公开接口不可见：

```bash
curl -s "http://localhost:8080/api/products/$PRODUCT_ID"
```

Expected: 返回 `{"code":404,"message":"商品不存在或已下架"}`。

- [ ] **Step 11: 测试商品重新上架**

```bash
curl -s "http://localhost:8080/api/admin/products/$PRODUCT_ID/status?status=1" -X PUT \
  -H "Authorization: Bearer $TOKEN"
```

Expected: `{"code":200,"message":"success"}`。

- [ ] **Step 12: 测试图片上传**

```bash
# 创建一个测试图片文件
echo "fake image content" > /tmp/test-image.jpg

curl -s http://localhost:8080/api/admin/products/upload \
  -H "Authorization: Bearer $TOKEN" \
  -F "file=@/tmp/test-image.jpg"
```

Expected: 返回 MinIO 文件 URL，格式如 `http://localhost:9000/ecommerce-images/product/2026/06/01/<uuid>.jpg`。

- [ ] **Step 13: 测试分类价格筛选**

先创建第二个商品用于筛选测试：

```bash
curl -s http://localhost:8080/api/admin/products -X POST \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d '{
    "name": "入门级耳机",
    "description": "平价耳机",
    "categoryId": 1,
    "price": 99.00
  }'
```

按价格区间筛选：

```bash
curl -s "http://localhost:8080/api/products?minPrice=50&maxPrice=200&pageNum=1&pageSize=10" | python -m json.tool
```

Expected: 返回价格在 50-200 之间的商品（含耳机，不含 iPhone）。

- [ ] **Step 14: 测试分类删除保护**

```bash
# 尝试删除有子分类的分类
curl -s http://localhost:8080/api/categories/1 -X DELETE \
  -H "Authorization: Bearer $TOKEN"
```

Expected: 返回 `{"code":400,"message":"该分类下有子分类，无法删除"}`。

- [ ] **Step 15: 测试 API 文档**

访问 `http://localhost:8080/doc.html`，确认以下接口组已展示：
- CategoryController: 分类树、分类 CRUD
- ProductController: 商品列表、商品详情
- AdminProductController: 商品管理 CRUD、图片上传

Expected: Swagger UI 页面正常显示所有接口。

- [ ] **Step 16: 清理测试数据（可选）**

```bash
docker exec ecommerce-mysql mysql -uroot -proot123456 -e "
  USE ecommerce;
  DELETE FROM product_sku WHERE product_id IN (SELECT id FROM product WHERE name LIKE '%test_product_%');
  DELETE FROM product WHERE name LIKE '%test_product_%';
  DELETE FROM category WHERE name LIKE 'test_cat_%';
"
```

- [ ] **Step 17: Commit（如有遗漏修改）**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add -A
git commit -m "chore: phase 2 acceptance testing complete"
```

---

## Phase 2 完成标志

- [ ] 数据库 category / product / product_sku 三张表创建成功
- [ ] MinIO 容器启动，bucket 配置完成
- [ ] MinioConfig + MinioService 可正常上传/删除文件
- [ ] 分类树形结构接口正常（支持多级）
- [ ] 分类 CRUD 接口正常（创建/更新/删除/启禁用）
- [ ] 商品公开列表接口正常（关键词搜索、分类过滤、价格区间、分页、排序）
- [ ] 商品详情接口正常（含 SKU 列表）
- [ ] 后台商品 CRUD 接口正常（创建含 SKU、更新含 SKU、删除、上架/下架）
- [ ] 图片上传接口正常
- [ ] SecurityConfig 保护后台管理接口
- [ ] Knife4j API 文档展示所有新接口
- [ ] CategoryServiceTest 全部通过
- [ ] ProductServiceTest 全部通过
- [ ] curl 验收测试全部通过

## API 接口清单

| 方法 | 路径 | 说明 | 认证 |
|------|------|------|------|
| GET | /api/categories/tree | 分类树形结构 | 公开 |
| GET | /api/categories/list | 分类平铺列表 | ADMIN |
| GET | /api/categories/{id} | 分类详情 | ADMIN |
| POST | /api/categories | 创建分类 | ADMIN |
| PUT | /api/categories/{id} | 更新分类 | ADMIN |
| DELETE | /api/categories/{id} | 删除分类 | ADMIN |
| PUT | /api/categories/{id}/status | 更新分类状态 | ADMIN |
| GET | /api/products | 商品分页列表 | 公开 |
| GET | /api/products/{id} | 商品详情（含SKU） | 公开 |
| GET | /api/admin/products | 管理后台商品列表 | ADMIN |
| GET | /api/admin/products/{id} | 管理后台商品详情 | ADMIN |
| POST | /api/admin/products | 创建商品（含SKU） | ADMIN |
| PUT | /api/admin/products/{id} | 更新商品（含SKU） | ADMIN |
| DELETE | /api/admin/products/{id} | 删除商品 | ADMIN |
| PUT | /api/admin/products/{id}/status | 上架/下架 | ADMIN |
| POST | /api/admin/products/upload | 图片上传 | ADMIN |

## 下一步

Phase 2 完成后，继续执行 **Phase 3: 购物车**（详细计划文件 `2026-06-01-phase3-cart.md`）。
