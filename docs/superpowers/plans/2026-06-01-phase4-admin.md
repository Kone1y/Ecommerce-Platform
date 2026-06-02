# Phase 4: 后台管理 + 数据仪表盘 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 实现管理后台接口，包括商品/订单/用户管理和数据统计仪表盘。

**Architecture:** 使用自定义 @AdminOnly 注解 + AOP 切面实现管理员权限校验。统计数据通过 SQL 聚合查询获取。分页列表复用 MyBatis-Plus Page。

**Tech Stack:** Spring Boot 3, MyBatis-Plus 3.5.5, Spring AOP, Knife4j 4.4.0

**Project Root:** `D:\AppCode\langchain\ecommerce-platform`
**Backend Root:** `D:\AppCode\langchain\ecommerce-platform\backend`
**Base Package:** `com.ecommerce`

**Prerequisites:** Phase 1-3 已完成。Product, ProductSku, Category, Order, OrderItem, CartItem 实体和 Mapper 已存在。SecurityConfig 已配置 `.requestMatchers("/api/admin/**").hasRole("ADMIN")`。

---

### File Structure

```
backend/src/main/java/com/ecommerce/
  common/
    annotation/
      AdminOnly.java                          (NEW)
    aspect/
      AdminAspect.java                        (NEW)
  admin/
    dto/
      AdminProductRequest.java                (NEW)
      AdminProductUpdateRequest.java          (NEW)
      AdminProductQueryRequest.java           (NEW)
      AdminOrderQueryRequest.java             (NEW)
      AdminUserQueryRequest.java              (NEW)
      DashboardOverviewVO.java                (NEW)
      SalesTrendVO.java                       (NEW)
      TopProductVO.java                       (NEW)
      OrderStatusVO.java                      (NEW)
      UserRegistrationTrendVO.java            (NEW)
    controller/
      AdminProductController.java             (NEW)
      AdminOrderController.java               (NEW)
      AdminUserController.java               (NEW)
      DashboardController.java               (NEW)
    service/
      AdminProductService.java                (NEW)
      AdminOrderService.java                 (NEW)
      AdminUserService.java                   (NEW)
      StatisticsService.java                 (NEW)
    mapper/
      StatisticsMapper.java                   (NEW)
```

---

### Task 1: @AdminOnly 注解 + AOP 权限校验

**Files:**
- Create: `backend/src/main/java/com/ecommerce/common/annotation/AdminOnly.java`
- Create: `backend/src/main/java/com/ecommerce/common/aspect/AdminAspect.java`
- Modify: `backend/pom.xml` (add spring-boot-starter-aop dependency)

- [ ] **Step 1: 在 pom.xml 添加 AOP 依赖**

在 `backend/pom.xml` 的 `<dependencies>` 中添加：

```xml
<!-- Spring AOP -->
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-aop</artifactId>
</dependency>
```

- [ ] **Step 2: 创建 AdminOnly 注解**

`backend/src/main/java/com/ecommerce/common/annotation/AdminOnly.java`:

```java
package com.ecommerce.common.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 标注在 Controller 方法上，表示该接口仅限管理员访问。
 * AOP 切面会校验当前登录用户的 role 是否为 ADMIN。
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface AdminOnly {
}
```

- [ ] **Step 3: 创建 AdminAspect 切面**

`backend/src/main/java/com/ecommerce/common/aspect/AdminAspect.java`:

```java
package com.ecommerce.common.aspect;

import com.ecommerce.common.annotation.AdminOnly;
import com.ecommerce.common.exception.BizException;
import com.ecommerce.security.SecurityUserDetails;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;

@Slf4j
@Aspect
@Component
public class AdminAspect {

    @Before("@annotation(com.ecommerce.common.annotation.AdminOnly)")
    public void checkAdmin(JoinPoint joinPoint) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null || !authentication.isAuthenticated()) {
            log.warn("未登录用户尝试访问管理员接口");
            throw new BizException(401, "请先登录");
        }

        Object principal = authentication.getPrincipal();
        if (!(principal instanceof SecurityUserDetails userDetails)) {
            log.warn("非 SecurityUserDetails principal 尝试访问管理员接口: {}", principal.getClass());
            throw new BizException(403, "无管理员权限");
        }

        if (!"ADMIN".equals(userDetails.getRole())) {
            MethodSignature signature = (MethodSignature) joinPoint.getSignature();
            Method method = signature.getMethod();
            log.warn("用户[userId={}, role={}]尝试访问管理员接口: {}",
                    userDetails.getUserId(), userDetails.getRole(), method.getName());
            throw new BizException(403, "无管理员权限");
        }
    }
}
```

- [ ] **Step 4: 验证编译**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn compile -q
```

Expected: 编译成功，无错误。

- [ ] **Step 5: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add backend/pom.xml backend/src/main/java/com/ecommerce/common/annotation/ backend/src/main/java/com/ecommerce/common/aspect/
git commit -m "feat: add @AdminOnly annotation and AOP aspect for admin authorization"
```

---

### Task 2: 后台商品管理 - AdminProductController

**Files:**
- Create: `backend/src/main/java/com/ecommerce/admin/dto/AdminProductQueryRequest.java`
- Create: `backend/src/main/java/com/ecommerce/admin/dto/AdminProductRequest.java`
- Create: `backend/src/main/java/com/ecommerce/admin/dto/AdminProductUpdateRequest.java`
- Create: `backend/src/main/java/com/ecommerce/admin/service/AdminProductService.java`
- Create: `backend/src/main/java/com/ecommerce/admin/controller/AdminProductController.java`

- [ ] **Step 1: 创建 AdminProductQueryRequest.java**

`backend/src/main/java/com/ecommerce/admin/dto/AdminProductQueryRequest.java`:

```java
package com.ecommerce.admin.dto;

import lombok.Data;

@Data
public class AdminProductQueryRequest {

    /** 商品名称（模糊搜索） */
    private String name;

    /** 分类ID */
    private Long categoryId;

    /** 商品状态：1-上架 0-下架 */
    private Integer status;

    /** 页码，从1开始 */
    private Integer pageNum = 1;

    /** 每页条数 */
    private Integer pageSize = 10;
}
```

- [ ] **Step 2: 创建 AdminProductRequest.java**

`backend/src/main/java/com/ecommerce/admin/dto/AdminProductRequest.java`:

```java
package com.ecommerce.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
public class AdminProductRequest {

    @NotBlank(message = "商品名称不能为空")
    @Size(max = 200, message = "商品名称不能超过200个字符")
    private String name;

    @NotNull(message = "分类ID不能为空")
    private Long categoryId;

    private String mainImage;

    private List<String> images;

    @NotBlank(message = "商品描述不能为空")
    private String description;

    @NotNull(message = "商品价格不能为空")
    private BigDecimal price;

    private BigDecimal originalPrice;

    /** 商品状态：1-上架 0-下架 */
    private Integer status = 0;

    /** SKU 列表 */
    private List<SkuDTO> skuList;

    @Data
    public static class SkuDTO {

        @NotBlank(message = "SKU名称不能为空")
        private String skuName;

        @NotBlank(message = "规格不能为空")
        private String specs;

        @NotNull(message = "SKU价格不能为空")
        private BigDecimal price;

        @NotNull(message = "SKU库存不能为空")
        private Integer stock;

        private String skuImage;
    }
}
```

- [ ] **Step 3: 创建 AdminProductUpdateRequest.java**

`backend/src/main/java/com/ecommerce/admin/dto/AdminProductUpdateRequest.java`:

```java
package com.ecommerce.admin.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
public class AdminProductUpdateRequest {

    private String name;

    private Long categoryId;

    private String mainImage;

    private List<String> images;

    private String description;

    private BigDecimal price;

    private BigDecimal originalPrice;

    private Integer status;

    /** SKU 列表（传入则全量更新） */
    private List<AdminProductRequest.SkuDTO> skuList;
}
```

- [ ] **Step 4: 创建 AdminProductService.java**

`backend/src/main/java/com/ecommerce/admin/service/AdminProductService.java`:

```java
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
import com.fasterxml.jackson.databind.ObjectMapper;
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
    private final ObjectMapper objectMapper;

    /**
     * 分页查询商品列表（管理后台）
     */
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

    /**
     * 创建商品（含 SKU）
     */
    @Transactional
    public Long createProduct(AdminProductRequest request) {
        Product product = new Product();
        product.setName(request.getName());
        product.setCategoryId(request.getCategoryId());
        product.setMainImage(request.getMainImage());
        product.setDescription(request.getDescription());
        product.setPrice(request.getPrice());
        product.setOriginalPrice(request.getOriginalPrice());
        product.setStatus(request.getStatus());

        // 将图片列表转为 JSON 字符串存储
        if (request.getImages() != null && !request.getImages().isEmpty()) {
            try {
                product.setImages(objectMapper.writeValueAsString(request.getImages()));
            } catch (Exception e) {
                throw new BizException(500, "图片列表序列化失败");
            }
        }

        productMapper.insert(product);

        // 创建 SKU 列表
        if (request.getSkuList() != null && !request.getSkuList().isEmpty()) {
            saveSkus(product.getId(), request.getSkuList());
        }

        return product.getId();
    }

    /**
     * 更新商品（含 SKU）
     */
    @Transactional
    public void updateProduct(Long productId, AdminProductUpdateRequest request) {
        Product product = productMapper.selectById(productId);
        if (product == null) {
            throw new BizException(404, "商品不存在");
        }

        if (request.getName() != null) {
            product.setName(request.getName());
        }
        if (request.getCategoryId() != null) {
            product.setCategoryId(request.getCategoryId());
        }
        if (request.getMainImage() != null) {
            product.setMainImage(request.getMainImage());
        }
        if (request.getImages() != null) {
            try {
                product.setImages(objectMapper.writeValueAsString(request.getImages()));
            } catch (Exception e) {
                throw new BizException(500, "图片列表序列化失败");
            }
        }
        if (request.getDescription() != null) {
            product.setDescription(request.getDescription());
        }
        if (request.getPrice() != null) {
            product.setPrice(request.getPrice());
        }
        if (request.getOriginalPrice() != null) {
            product.setOriginalPrice(request.getOriginalPrice());
        }
        if (request.getStatus() != null) {
            product.setStatus(request.getStatus());
        }

        productMapper.updateById(product);

        // 如果传入了 SKU 列表，则全量更新 SKU
        if (request.getSkuList() != null) {
            // 删除旧 SKU
            productSkuMapper.delete(
                    new LambdaQueryWrapper<ProductSku>().eq(ProductSku::getProductId, productId)
            );
            // 创建新 SKU
            saveSkus(productId, request.getSkuList());
        }
    }

    /**
     * 修改商品上下架状态
     */
    public void updateProductStatus(Long productId, Integer status) {
        Product product = productMapper.selectById(productId);
        if (product == null) {
            throw new BizException(404, "商品不存在");
        }
        product.setStatus(status);
        productMapper.updateById(product);
    }

    /**
     * 删除商品（逻辑删除）
     */
    public void deleteProduct(Long productId) {
        Product product = productMapper.selectById(productId);
        if (product == null) {
            throw new BizException(404, "商品不存在");
        }
        productMapper.deleteById(productId);
        // 同时删除关联的 SKU
        productSkuMapper.delete(
                new LambdaQueryWrapper<ProductSku>().eq(ProductSku::getProductId, productId)
        );
    }

    /**
     * 保存 SKU 列表
     */
    private void saveSkus(Long productId, List<AdminProductRequest.SkuDTO> skuList) {
        for (AdminProductRequest.SkuDTO skuDto : skuList) {
            ProductSku sku = new ProductSku();
            sku.setProductId(productId);
            sku.setSkuName(skuDto.getSkuName());
            sku.setSpecs(skuDto.getSpecs());
            sku.setPrice(skuDto.getPrice());
            sku.setStock(skuDto.getStock());
            sku.setSkuImage(skuDto.getSkuImage());
            productSkuMapper.insert(sku);
        }
    }
}
```

- [ ] **Step 5: 创建 AdminProductController.java**

`backend/src/main/java/com/ecommerce/admin/controller/AdminProductController.java`:

```java
package com.ecommerce.admin.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ecommerce.admin.dto.AdminProductQueryRequest;
import com.ecommerce.admin.dto.AdminProductRequest;
import com.ecommerce.admin.dto.AdminProductUpdateRequest;
import com.ecommerce.admin.service.AdminProductService;
import com.ecommerce.common.annotation.AdminOnly;
import com.ecommerce.common.result.PageResult;
import com.ecommerce.common.result.Result;
import com.ecommerce.product.entity.Product;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/admin/products")
@RequiredArgsConstructor
public class AdminProductController {

    private final AdminProductService adminProductService;

    /**
     * 分页查询商品列表
     */
    @GetMapping
    @AdminOnly
    public Result<PageResult<Product>> list(AdminProductQueryRequest request) {
        Page<Product> page = adminProductService.listProducts(request);
        return Result.success(new PageResult<>(
                page.getRecords(), page.getTotal(), page.getCurrent(), page.getSize()
        ));
    }

    /**
     * 创建商品（含 SKU）
     */
    @PostMapping
    @AdminOnly
    public Result<Long> create(@Valid @RequestBody AdminProductRequest request) {
        Long productId = adminProductService.createProduct(request);
        return Result.success(productId);
    }

    /**
     * 更新商品（含 SKU）
     */
    @PutMapping("/{id}")
    @AdminOnly
    public Result<Void> update(@PathVariable Long id,
                               @Valid @RequestBody AdminProductUpdateRequest request) {
        adminProductService.updateProduct(id, request);
        return Result.success();
    }

    /**
     * 修改商品上下架状态
     */
    @PutMapping("/{id}/status")
    @AdminOnly
    public Result<Void> updateStatus(@PathVariable Long id,
                                      @RequestBody Map<String, Integer> body) {
        Integer status = body.get("status");
        if (status == null || (status != 0 && status != 1)) {
            return Result.error(400, "status 只能为 0（下架）或 1（上架）");
        }
        adminProductService.updateProductStatus(id, status);
        return Result.success();
    }

    /**
     * 删除商品（逻辑删除）
     */
    @DeleteMapping("/{id}")
    @AdminOnly
    public Result<Void> delete(@PathVariable Long id) {
        adminProductService.deleteProduct(id);
        return Result.success();
    }
}
```

- [ ] **Step 6: 验证编译**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn compile -q
```

Expected: 编译成功。

- [ ] **Step 7: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add backend/src/main/java/com/ecommerce/admin/
git commit -m "feat: add admin product management controller and service"
```

---

### Task 3: 后台订单管理 - AdminOrderController

**Files:**
- Create: `backend/src/main/java/com/ecommerce/admin/dto/AdminOrderQueryRequest.java`
- Create: `backend/src/main/java/com/ecommerce/admin/service/AdminOrderService.java`
- Create: `backend/src/main/java/com/ecommerce/admin/controller/AdminOrderController.java`

**Order 状态枚举约定:**
- 0: 待支付
- 1: 已支付/待发货
- 2: 已发货/待收货
- 3: 已完成
- 4: 已取消
- 5: 已关闭（超时取消）
- 6: 退款中
- 7: 已退款

- [ ] **Step 1: 创建 AdminOrderQueryRequest.java**

`backend/src/main/java/com/ecommerce/admin/dto/AdminOrderQueryRequest.java`:

```java
package com.ecommerce.admin.dto;

import lombok.Data;

@Data
public class AdminOrderQueryRequest {

    /** 订单号 */
    private String orderNo;

    /** 用户ID */
    private Long userId;

    /** 订单状态 */
    private Integer status;

    /** 页码，从1开始 */
    private Integer pageNum = 1;

    /** 每页条数 */
    private Integer pageSize = 10;
}
```

- [ ] **Step 2: 创建 AdminOrderService.java**

`backend/src/main/java/com/ecommerce/admin/service/AdminOrderService.java`:

```java
package com.ecommerce.admin.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ecommerce.admin.dto.AdminOrderQueryRequest;
import com.ecommerce.common.exception.BizException;
import com.ecommerce.order.entity.Order;
import com.ecommerce.order.entity.OrderItem;
import com.ecommerce.order.mapper.OrderItemMapper;
import com.ecommerce.order.mapper.OrderMapper;
import com.ecommerce.product.entity.ProductSku;
import com.ecommerce.product.mapper.ProductSkuMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AdminOrderService {

    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final ProductSkuMapper productSkuMapper;

    /**
     * 分页查询订单列表
     */
    public Page<Order> listOrders(AdminOrderQueryRequest request) {
        Page<Order> page = new Page<>(request.getPageNum(), request.getPageSize());
        LambdaQueryWrapper<Order> wrapper = new LambdaQueryWrapper<>();

        if (StringUtils.hasText(request.getOrderNo())) {
            wrapper.like(Order::getOrderNo, request.getOrderNo());
        }
        if (request.getUserId() != null) {
            wrapper.eq(Order::getUserId, request.getUserId());
        }
        if (request.getStatus() != null) {
            wrapper.eq(Order::getStatus, request.getStatus());
        }
        wrapper.orderByDesc(Order::getCreateTime);

        return orderMapper.selectPage(page, wrapper);
    }

    /**
     * 获取订单详情（含订单项）
     */
    public Order getOrderDetail(Long orderId) {
        Order order = orderMapper.selectById(orderId);
        if (order == null) {
            throw new BizException(404, "订单不存在");
        }

        List<OrderItem> items = orderItemMapper.selectList(
                new LambdaQueryWrapper<OrderItem>().eq(OrderItem::getOrderId, orderId)
        );
        order.setItems(items);
        return order;
    }

    /**
     * 订单发货（状态 1→2）
     */
    @Transactional
    public void shipOrder(Long orderId) {
        Order order = orderMapper.selectById(orderId);
        if (order == null) {
            throw new BizException(404, "订单不存在");
        }
        if (order.getStatus() != 1) {
            throw new BizException(400, "订单状态不允许发货，当前状态: " + order.getStatus());
        }
        order.setStatus(2);
        orderMapper.updateById(order);
    }

    /**
     * 处理退款（状态 1→7，直接退款处理）
     */
    @Transactional
    public void refundOrder(Long orderId) {
        Order order = orderMapper.selectById(orderId);
        if (order == null) {
            throw new BizException(404, "订单不存在");
        }
        if (order.getStatus() != 1) {
            throw new BizException(400, "只有已支付未发货的订单可以退款，当前状态: " + order.getStatus());
        }

        // 恢复 SKU 库存
        List<OrderItem> items = orderItemMapper.selectList(
                new LambdaQueryWrapper<OrderItem>().eq(OrderItem::getOrderId, orderId)
        );
        for (OrderItem item : items) {
            ProductSku sku = productSkuMapper.selectById(item.getSkuId());
            if (sku != null) {
                sku.setStock(sku.getStock() + item.getQuantity());
                productSkuMapper.updateById(sku);
            }
        }

        order.setStatus(7);
        orderMapper.updateById(order);
    }
}
```

- [ ] **Step 3: 创建 AdminOrderController.java**

`backend/src/main/java/com/ecommerce/admin/controller/AdminOrderController.java`:

```java
package com.ecommerce.admin.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ecommerce.admin.dto.AdminOrderQueryRequest;
import com.ecommerce.admin.service.AdminOrderService;
import com.ecommerce.common.annotation.AdminOnly;
import com.ecommerce.common.result.PageResult;
import com.ecommerce.common.result.Result;
import com.ecommerce.order.entity.Order;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/orders")
@RequiredArgsConstructor
public class AdminOrderController {

    private final AdminOrderService adminOrderService;

    /**
     * 分页查询订单列表
     */
    @GetMapping
    @AdminOnly
    public Result<PageResult<Order>> list(AdminOrderQueryRequest request) {
        Page<Order> page = adminOrderService.listOrders(request);
        return Result.success(new PageResult<>(
                page.getRecords(), page.getTotal(), page.getCurrent(), page.getSize()
        ));
    }

    /**
     * 获取订单详情（含订单项）
     */
    @GetMapping("/{id}")
    @AdminOnly
    public Result<Order> detail(@PathVariable Long id) {
        return Result.success(adminOrderService.getOrderDetail(id));
    }

    /**
     * 订单发货（状态 1→2）
     */
    @PutMapping("/{id}/ship")
    @AdminOnly
    public Result<Void> ship(@PathVariable Long id) {
        adminOrderService.shipOrder(id);
        return Result.success();
    }

    /**
     * 处理退款（状态 1→7）
     */
    @PutMapping("/{id}/refund")
    @AdminOnly
    public Result<Void> refund(@PathVariable Long id) {
        adminOrderService.refundOrder(id);
        return Result.success();
    }
}
```

- [ ] **Step 4: 验证编译**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn compile -q
```

Expected: 编译成功。

- [ ] **Step 5: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add backend/src/main/java/com/ecommerce/admin/
git commit -m "feat: add admin order management controller and service"
```

---

### Task 4: 后台用户管理 - AdminUserController

**Files:**
- Create: `backend/src/main/java/com/ecommerce/admin/dto/AdminUserQueryRequest.java`
- Create: `backend/src/main/java/com/ecommerce/admin/service/AdminUserService.java`
- Create: `backend/src/main/java/com/ecommerce/admin/controller/AdminUserController.java`

- [ ] **Step 1: 创建 AdminUserQueryRequest.java**

`backend/src/main/java/com/ecommerce/admin/dto/AdminUserQueryRequest.java`:

```java
package com.ecommerce.admin.dto;

import lombok.Data;

@Data
public class AdminUserQueryRequest {

    /** 用户名（模糊搜索） */
    private String username;

    /** 手机号 */
    private String phone;

    /** 状态：1-正常 0-禁用 */
    private Integer status;

    /** 角色：USER/ADMIN */
    private String role;

    /** 页码，从1开始 */
    private Integer pageNum = 1;

    /** 每页条数 */
    private Integer pageSize = 10;
}
```

- [ ] **Step 2: 创建 AdminUserService.java**

`backend/src/main/java/com/ecommerce/admin/service/AdminUserService.java`:

```java
package com.ecommerce.admin.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ecommerce.admin.dto.AdminUserQueryRequest;
import com.ecommerce.common.exception.BizException;
import com.ecommerce.user.entity.User;
import com.ecommerce.user.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class AdminUserService {

    private final UserMapper userMapper;

    /**
     * 分页查询用户列表
     */
    public Page<User> listUsers(AdminUserQueryRequest request) {
        Page<User> page = new Page<>(request.getPageNum(), request.getPageSize());
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();

        if (StringUtils.hasText(request.getUsername())) {
            wrapper.like(User::getUsername, request.getUsername());
        }
        if (StringUtils.hasText(request.getPhone())) {
            wrapper.like(User::getPhone, request.getPhone());
        }
        if (request.getStatus() != null) {
            wrapper.eq(User::getStatus, request.getStatus());
        }
        if (StringUtils.hasText(request.getRole())) {
            wrapper.eq(User::getRole, request.getRole());
        }
        wrapper.orderByDesc(User::getCreateTime);

        Page<User> result = userMapper.selectPage(page, wrapper);
        // 清除密码字段
        result.getRecords().forEach(u -> u.setPasswordHash(null));
        return result;
    }

    /**
     * 获取用户详情
     */
    public User getUserDetail(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(404, "用户不存在");
        }
        user.setPasswordHash(null);
        return user;
    }

    /**
     * 启用/禁用用户
     */
    public void updateUserStatus(Long userId, Integer status) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(404, "用户不存在");
        }
        user.setStatus(status);
        userMapper.updateById(user);
    }
}
```

- [ ] **Step 3: 创建 AdminUserController.java**

`backend/src/main/java/com/ecommerce/admin/controller/AdminUserController.java`:

```java
package com.ecommerce.admin.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ecommerce.admin.dto.AdminUserQueryRequest;
import com.ecommerce.admin.service.AdminUserService;
import com.ecommerce.common.annotation.AdminOnly;
import com.ecommerce.common.result.PageResult;
import com.ecommerce.common.result.Result;
import com.ecommerce.user.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/admin/users")
@RequiredArgsConstructor
public class AdminUserController {

    private final AdminUserService adminUserService;

    /**
     * 分页查询用户列表
     */
    @GetMapping
    @AdminOnly
    public Result<PageResult<User>> list(AdminUserQueryRequest request) {
        Page<User> page = adminUserService.listUsers(request);
        return Result.success(new PageResult<>(
                page.getRecords(), page.getTotal(), page.getCurrent(), page.getSize()
        ));
    }

    /**
     * 获取用户详情
     */
    @GetMapping("/{id}")
    @AdminOnly
    public Result<User> detail(@PathVariable Long id) {
        return Result.success(adminUserService.getUserDetail(id));
    }

    /**
     * 启用/禁用用户
     */
    @PutMapping("/{id}/status")
    @AdminOnly
    public Result<Void> updateStatus(@PathVariable Long id,
                                     @RequestBody Map<String, Integer> body) {
        Integer status = body.get("status");
        if (status == null || (status != 0 && status != 1)) {
            return Result.error(400, "status 只能为 0（禁用）或 1（启用）");
        }
        adminUserService.updateUserStatus(id, status);
        return Result.success();
    }
}
```

- [ ] **Step 4: 验证编译**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn compile -q
```

Expected: 编译成功。

- [ ] **Step 5: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add backend/src/main/java/com/ecommerce/admin/
git commit -m "feat: add admin user management controller and service"
```

---

### Task 5: 数据统计服务 - StatisticsService

**Files:**
- Create: `backend/src/main/java/com/ecommerce/admin/dto/DashboardOverviewVO.java`
- Create: `backend/src/main/java/com/ecommerce/admin/dto/SalesTrendVO.java`
- Create: `backend/src/main/java/com/ecommerce/admin/dto/TopProductVO.java`
- Create: `backend/src/main/java/com/ecommerce/admin/dto/OrderStatusVO.java`
- Create: `backend/src/main/java/com/ecommerce/admin/dto/UserRegistrationTrendVO.java`
- Create: `backend/src/main/java/com/ecommerce/admin/mapper/StatisticsMapper.java`
- Create: `backend/src/main/java/com/ecommerce/admin/service/StatisticsService.java`

- [ ] **Step 1: 创建 DashboardOverviewVO.java**

`backend/src/main/java/com/ecommerce/admin/dto/DashboardOverviewVO.java`:

```java
package com.ecommerce.admin.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class DashboardOverviewVO {

    /** 总用户数 */
    private Long totalUsers;

    /** 总订单数 */
    private Long totalOrders;

    /** 总销售额 */
    private BigDecimal totalSales;

    /** 今日订单数 */
    private Long todayOrders;

    /** 今日销售额 */
    private BigDecimal todaySales;
}
```

- [ ] **Step 2: 创建 SalesTrendVO.java**

`backend/src/main/java/com/ecommerce/admin/dto/SalesTrendVO.java`:

```java
package com.ecommerce.admin.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class SalesTrendVO {

    /** 日期 */
    private LocalDate date;

    /** 当日订单数 */
    private Long orderCount;

    /** 当日销售额 */
    private BigDecimal salesAmount;
}
```

- [ ] **Step 3: 创建 TopProductVO.java**

`backend/src/main/java/com/ecommerce/admin/dto/TopProductVO.java`:

```java
package com.ecommerce.admin.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class TopProductVO {

    /** 商品ID */
    private Long productId;

    /** 商品名称 */
    private String productName;

    /** 商品主图 */
    private String mainImage;

    /** 销售总量 */
    private Long totalQuantity;

    /** 销售总额 */
    private BigDecimal totalAmount;
}
```

- [ ] **Step 4: 创建 OrderStatusVO.java**

`backend/src/main/java/com/ecommerce/admin/dto/OrderStatusVO.java`:

```java
package com.ecommerce.admin.dto;

import lombok.Data;

@Data
public class OrderStatusVO {

    /** 订单状态 */
    private Integer status;

    /** 状态描述 */
    private String statusName;

    /** 该状态下的订单数量 */
    private Long count;
}
```

- [ ] **Step 5: 创建 UserRegistrationTrendVO.java**

`backend/src/main/java/com/ecommerce/admin/dto/UserRegistrationTrendVO.java`:

```java
package com.ecommerce.admin.dto;

import lombok.Data;

import java.time.LocalDate;

@Data
public class UserRegistrationTrendVO {

    /** 日期 */
    private LocalDate date;

    /** 当日注册用户数 */
    private Long count;
}
```

- [ ] **Step 6: 创建 StatisticsMapper.java**

`backend/src/main/java/com/ecommerce/admin/mapper/StatisticsMapper.java`:

```java
package com.ecommerce.admin.mapper;

import com.ecommerce.admin.dto.SalesTrendVO;
import com.ecommerce.admin.dto.TopProductVO;
import com.ecommerce.admin.dto.UserRegistrationTrendVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Mapper
public interface StatisticsMapper {

    /**
     * 总用户数
     */
    @Select("SELECT COUNT(*) FROM user WHERE deleted = 0")
    Long countTotalUsers();

    /**
     * 总订单数
     */
    @Select("SELECT COUNT(*) FROM orders WHERE deleted = 0")
    Long countTotalOrders();

    /**
     * 总销售额（已支付及后续状态的订单）
     */
    @Select("SELECT IFNULL(SUM(total_amount), 0) FROM orders WHERE deleted = 0 AND status >= 1 AND status <= 3")
    BigDecimal sumTotalSales();

    /**
     * 今日订单数
     */
    @Select("SELECT COUNT(*) FROM orders WHERE deleted = 0 AND DATE(create_time) = CURDATE()")
    Long countTodayOrders();

    /**
     * 今日销售额
     */
    @Select("SELECT IFNULL(SUM(total_amount), 0) FROM orders WHERE deleted = 0 AND status >= 1 AND status <= 3 AND DATE(create_time) = CURDATE()")
    BigDecimal sumTodaySales();

    /**
     * 按日统计销售趋势（最近 N 天）
     */
    @Select("SELECT DATE(create_time) AS date, " +
            "COUNT(*) AS order_count, " +
            "IFNULL(SUM(total_amount), 0) AS sales_amount " +
            "FROM orders " +
            "WHERE deleted = 0 AND status >= 1 AND status <= 3 AND create_time >= #{startDate} " +
            "GROUP BY DATE(create_time) " +
            "ORDER BY date ASC")
    List<SalesTrendVO> selectSalesTrend(@Param("startDate") LocalDate startDate);

    /**
     * 热销商品排行（按销量降序，取前 limit 条）
     */
    @Select("SELECT oi.product_id, p.name AS product_name, p.main_image AS main_image, " +
            "SUM(oi.quantity) AS total_quantity, SUM(oi.total_price) AS total_amount " +
            "FROM order_item oi " +
            "INNER JOIN product p ON oi.product_id = p.id " +
            "INNER JOIN orders o ON oi.order_id = o.id " +
            "WHERE o.deleted = 0 AND o.status >= 1 AND o.status <= 3 " +
            "GROUP BY oi.product_id, p.name, p.main_image " +
            "ORDER BY total_quantity DESC " +
            "LIMIT #{limit}")
    List<TopProductVO> selectTopProducts(@Param("limit") int limit);

    /**
     * 订单状态分布
     */
    @Select("SELECT status, COUNT(*) AS count FROM orders WHERE deleted = 0 GROUP BY status ORDER BY status")
    List<OrderStatusVO> selectOrderStatusDistribution();

    /**
     * 按日统计用户注册趋势（最近 N 天）
     */
    @Select("SELECT DATE(create_time) AS date, COUNT(*) AS count " +
            "FROM user " +
            "WHERE deleted = 0 AND create_time >= #{startDate} " +
            "GROUP BY DATE(create_time) " +
            "ORDER BY date ASC")
    List<UserRegistrationTrendVO> selectUserRegistrationTrend(@Param("startDate") LocalDate startDate);
}
```

- [ ] **Step 7: 创建 StatisticsService.java**

`backend/src/main/java/com/ecommerce/admin/service/StatisticsService.java`:

```java
package com.ecommerce.admin.service;

import com.ecommerce.admin.dto.*;
import com.ecommerce.admin.mapper.StatisticsMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class StatisticsService {

    private final StatisticsMapper statisticsMapper;

    /**
     * 获取仪表盘概览数据
     */
    public DashboardOverviewVO getOverview() {
        DashboardOverviewVO vo = new DashboardOverviewVO();
        vo.setTotalUsers(statisticsMapper.countTotalUsers());
        vo.setTotalOrders(statisticsMapper.countTotalOrders());
        vo.setTotalSales(statisticsMapper.sumTotalSales());
        vo.setTodayOrders(statisticsMapper.countTodayOrders());
        vo.setTodaySales(statisticsMapper.sumTodaySales());
        return vo;
    }

    /**
     * 获取销售趋势数据
     * @param days 天数（7 或 30）
     */
    public List<SalesTrendVO> getSalesTrend(int days) {
        if (days != 7 && days != 30) {
            days = 7;
        }
        LocalDate startDate = LocalDate.now().minusDays(days - 1);
        List<SalesTrendVO> dbResult = statisticsMapper.selectSalesTrend(startDate);
        return fillMissingDates(dbResult, startDate, days);
    }

    /**
     * 获取热销商品排行
     */
    public List<TopProductVO> getTopProducts(int limit) {
        if (limit <= 0 || limit > 50) {
            limit = 10;
        }
        return statisticsMapper.selectTopProducts(limit);
    }

    /**
     * 获取订单状态分布
     */
    public List<OrderStatusVO> getOrderStatusDistribution() {
        List<OrderStatusVO> list = statisticsMapper.selectOrderStatusDistribution();
        // 填充状态名称
        list.forEach(vo -> vo.setStatusName(getStatusName(vo.getStatus())));
        return list;
    }

    /**
     * 获取用户注册趋势
     */
    public List<UserRegistrationTrendVO> getUserRegistrationTrend(int days) {
        if (days != 7 && days != 30) {
            days = 7;
        }
        LocalDate startDate = LocalDate.now().minusDays(days - 1);
        List<UserRegistrationTrendVO> dbResult = statisticsMapper.selectUserRegistrationTrend(startDate);
        return fillMissingUserDates(dbResult, startDate, days);
    }

    /**
     * 为销售趋势填充缺失的日期（没有数据的日期补0）
     */
    private List<SalesTrendVO> fillMissingDates(List<SalesTrendVO> dbResult, LocalDate startDate, int days) {
        List<SalesTrendVO> result = new ArrayList<>();
        java.util.Map<LocalDate, SalesTrendVO> dateMap = new java.util.HashMap<>();
        for (SalesTrendVO vo : dbResult) {
            dateMap.put(vo.getDate(), vo);
        }

        for (int i = 0; i < days; i++) {
            LocalDate date = startDate.plusDays(i);
            SalesTrendVO vo = dateMap.get(date);
            if (vo == null) {
                vo = new SalesTrendVO();
                vo.setDate(date);
                vo.setOrderCount(0L);
                vo.setSalesAmount(java.math.BigDecimal.ZERO);
            }
            result.add(vo);
        }
        return result;
    }

    /**
     * 为用户注册趋势填充缺失的日期
     */
    private List<UserRegistrationTrendVO> fillMissingUserDates(
            List<UserRegistrationTrendVO> dbResult, LocalDate startDate, int days) {
        List<UserRegistrationTrendVO> result = new ArrayList<>();
        java.util.Map<LocalDate, UserRegistrationTrendVO> dateMap = new java.util.HashMap<>();
        for (UserRegistrationTrendVO vo : dbResult) {
            dateMap.put(vo.getDate(), vo);
        }

        for (int i = 0; i < days; i++) {
            LocalDate date = startDate.plusDays(i);
            UserRegistrationTrendVO vo = dateMap.get(date);
            if (vo == null) {
                vo = new UserRegistrationTrendVO();
                vo.setDate(date);
                vo.setCount(0L);
            }
            result.add(vo);
        }
        return result;
    }

    private String getStatusName(Integer status) {
        if (status == null) return "未知";
        return switch (status) {
            case 0 -> "待支付";
            case 1 -> "待发货";
            case 2 -> "已发货";
            case 3 -> "已完成";
            case 4 -> "已取消";
            case 5 -> "已关闭";
            case 6 -> "退款中";
            case 7 -> "已退款";
            default -> "未知";
        };
    }
}
```

- [ ] **Step 8: 验证编译**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn compile -q
```

Expected: 编译成功。

- [ ] **Step 9: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add backend/src/main/java/com/ecommerce/admin/
git commit -m "feat: add statistics service with SQL aggregation queries"
```

---

### Task 6: 仪表盘接口 - DashboardController

**Files:**
- Create: `backend/src/main/java/com/ecommerce/admin/controller/DashboardController.java`

- [ ] **Step 1: 创建 DashboardController.java**

`backend/src/main/java/com/ecommerce/admin/controller/DashboardController.java`:

```java
package com.ecommerce.admin.controller;

import com.ecommerce.admin.dto.*;
import com.ecommerce.admin.service.StatisticsService;
import com.ecommerce.common.annotation.AdminOnly;
import com.ecommerce.common.result.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final StatisticsService statisticsService;

    /**
     * 仪表盘概览数据
     * 包含：总用户数、总订单数、总销售额、今日订单数、今日销售额
     */
    @GetMapping("/overview")
    @AdminOnly
    public Result<DashboardOverviewVO> overview() {
        return Result.success(statisticsService.getOverview());
    }

    /**
     * 销售趋势（按日）
     * @param days 天数，默认7，支持7或30
     */
    @GetMapping("/sales-trend")
    @AdminOnly
    public Result<List<SalesTrendVO>> salesTrend(
            @RequestParam(defaultValue = "7") int days) {
        return Result.success(statisticsService.getSalesTrend(days));
    }

    /**
     * 热销商品排行
     * @param limit 排行数量，默认10
     */
    @GetMapping("/top-products")
    @AdminOnly
    public Result<List<TopProductVO>> topProducts(
            @RequestParam(defaultValue = "10") int limit) {
        return Result.success(statisticsService.getTopProducts(limit));
    }

    /**
     * 订单状态分布
     */
    @GetMapping("/order-status")
    @AdminOnly
    public Result<List<OrderStatusVO>> orderStatus() {
        return Result.success(statisticsService.getOrderStatusDistribution());
    }

    /**
     * 用户注册趋势（按日）
     * @param days 天数，默认7，支持7或30
     */
    @GetMapping("/user-registration-trend")
    @AdminOnly
    public Result<List<UserRegistrationTrendVO>> userRegistrationTrend(
            @RequestParam(defaultValue = "7") int days) {
        return Result.success(statisticsService.getUserRegistrationTrend(days));
    }
}
```

- [ ] **Step 2: 验证编译**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn compile -q
```

Expected: 编译成功。

- [ ] **Step 3: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add backend/src/main/java/com/ecommerce/admin/controller/DashboardController.java
git commit -m "feat: add dashboard controller with statistics API endpoints"
```

---

### Task 7: 验收测试

**Files:**
- Create: `backend/src/test/java/com/ecommerce/admin/service/AdminProductServiceTest.java`
- Create: `backend/src/test/java/com/ecommerce/admin/service/AdminOrderServiceTest.java`
- Create: `backend/src/test/java/com/ecommerce/admin/service/AdminUserServiceTest.java`
- Create: `backend/src/test/java/com/ecommerce/admin/service/StatisticsServiceTest.java`
- Create: `backend/src/test/java/com/ecommerce/admin/controller/AdminControllerTest.java`

- [ ] **Step 1: 创建 AdminProductServiceTest.java**

`backend/src/test/java/com/ecommerce/admin/service/AdminProductServiceTest.java`:

```java
package com.ecommerce.admin.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ecommerce.admin.dto.AdminProductQueryRequest;
import com.ecommerce.admin.dto.AdminProductRequest;
import com.ecommerce.common.exception.BizException;
import com.ecommerce.product.entity.Product;
import com.ecommerce.product.mapper.ProductMapper;
import com.ecommerce.product.mapper.ProductSkuMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class AdminProductServiceTest {

    @Autowired
    private AdminProductService adminProductService;

    @Autowired
    private ProductMapper productMapper;

    @Autowired
    private ProductSkuMapper productSkuMapper;

    private static final String TEST_PRODUCT_PREFIX = "admin_test_prod_";

    @AfterEach
    void cleanup() {
        // 清理测试数据
        productMapper.delete(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<Product>()
                        .likeRight(Product::getName, TEST_PRODUCT_PREFIX)
        );
    }

    @Test
    void testCreateProduct() {
        AdminProductRequest request = new AdminProductRequest();
        request.setName(TEST_PRODUCT_PREFIX + "create_test");
        request.setCategoryId(1L);
        request.setDescription("测试商品描述");
        request.setPrice(new BigDecimal("99.99"));
        request.setOriginalPrice(new BigDecimal("199.99"));
        request.setStatus(0);
        request.setImages(List.of("http://img.test/1.jpg", "http://img.test/2.jpg"));

        Long productId = adminProductService.createProduct(request);
        assertNotNull(productId);

        Product saved = productMapper.selectById(productId);
        assertNotNull(saved);
        assertEquals(TEST_PRODUCT_PREFIX + "create_test", saved.getName());
        assertEquals(1L, saved.getCategoryId());
        assertEquals(0, saved.getStatus());
        assertEquals(0, new BigDecimal("99.99").compareTo(saved.getPrice()));
    }

    @Test
    void testCreateProductWithSkus() {
        AdminProductRequest request = new AdminProductRequest();
        request.setName(TEST_PRODUCT_PREFIX + "sku_test");
        request.setCategoryId(1L);
        request.setDescription("带SKU的商品");
        request.setPrice(new BigDecimal("100.00"));
        request.setStatus(0);

        AdminProductRequest.SkuDTO sku1 = new AdminProductRequest.SkuDTO();
        sku1.setSkuName("红色-XL");
        sku1.setSpecs("颜色:红色;尺码:XL");
        sku1.setPrice(new BigDecimal("110.00"));
        sku1.setStock(100);

        AdminProductRequest.SkuDTO sku2 = new AdminProductRequest.SkuDTO();
        sku2.setSkuName("蓝色-L");
        sku2.setSpecs("颜色:蓝色;尺码:L");
        sku2.setPrice(new BigDecimal("105.00"));
        sku2.setStock(50);

        request.setSkuList(List.of(sku1, sku2));

        Long productId = adminProductService.createProduct(request);
        assertNotNull(productId);

        // 验证 SKU 已保存
        var skus = productSkuMapper.selectList(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<com.ecommerce.product.entity.ProductSku>()
                        .eq(com.ecommerce.product.entity.ProductSku::getProductId, productId)
        );
        assertEquals(2, skus.size());
    }

    @Test
    void testListProducts() {
        // 创建测试数据
        for (int i = 0; i < 3; i++) {
            AdminProductRequest req = new AdminProductRequest();
            req.setName(TEST_PRODUCT_PREFIX + "list_" + i);
            req.setCategoryId(1L);
            req.setDescription("测试");
            req.setPrice(new BigDecimal("10.00"));
            req.setStatus(i % 2);
            adminProductService.createProduct(req);
        }

        // 按名称查询
        AdminProductQueryRequest query = new AdminProductQueryRequest();
        query.setName(TEST_PRODUCT_PREFIX);
        query.setPageNum(1);
        query.setPageSize(10);
        Page<Product> page = adminProductService.listProducts(query);

        assertTrue(page.getTotal() >= 3);
        assertTrue(page.getRecords().size() >= 3);
    }

    @Test
    void testUpdateProductStatus() {
        AdminProductRequest req = new AdminProductRequest();
        req.setName(TEST_PRODUCT_PREFIX + "status_test");
        req.setCategoryId(1L);
        req.setDescription("测试");
        req.setPrice(new BigDecimal("50.00"));
        req.setStatus(0);
        Long productId = adminProductService.createProduct(req);

        // 上架
        adminProductService.updateProductStatus(productId, 1);
        Product updated = productMapper.selectById(productId);
        assertEquals(1, updated.getStatus());

        // 下架
        adminProductService.updateProductStatus(productId, 0);
        updated = productMapper.selectById(productId);
        assertEquals(0, updated.getStatus());
    }

    @Test
    void testUpdateProduct() {
        AdminProductRequest req = new AdminProductRequest();
        req.setName(TEST_PRODUCT_PREFIX + "update_test");
        req.setCategoryId(1L);
        req.setDescription("原始描述");
        req.setPrice(new BigDecimal("50.00"));
        Long productId = adminProductService.createProduct(req);

        com.ecommerce.admin.dto.AdminProductUpdateRequest updateReq =
                new com.ecommerce.admin.dto.AdminProductUpdateRequest();
        updateReq.setName(TEST_PRODUCT_PREFIX + "update_test_modified");
        updateReq.setDescription("修改后描述");
        updateReq.setPrice(new BigDecimal("75.00"));

        adminProductService.updateProduct(productId, updateReq);

        Product updated = productMapper.selectById(productId);
        assertEquals(TEST_PRODUCT_PREFIX + "update_test_modified", updated.getName());
        assertEquals("修改后描述", updated.getDescription());
        assertEquals(0, new BigDecimal("75.00").compareTo(updated.getPrice()));
    }

    @Test
    void testDeleteProduct() {
        AdminProductRequest req = new AdminProductRequest();
        req.setName(TEST_PRODUCT_PREFIX + "delete_test");
        req.setCategoryId(1L);
        req.setDescription("测试");
        req.setPrice(new BigDecimal("50.00"));
        Long productId = adminProductService.createProduct(req);

        adminProductService.deleteProduct(productId);

        Product deleted = productMapper.selectById(productId);
        // 逻辑删除后 selectById 应返回 null
        assertNull(deleted);
    }

    @Test
    void testUpdateProductNotFound() {
        BizException ex = assertThrows(BizException.class,
                () -> adminProductService.updateProductStatus(99999L, 1));
        assertEquals(404, ex.getCode());
    }
}
```

- [ ] **Step 2: 创建 AdminOrderServiceTest.java**

`backend/src/test/java/com/ecommerce/admin/service/AdminOrderServiceTest.java`:

```java
package com.ecommerce.admin.service;

import com.ecommerce.admin.dto.AdminOrderQueryRequest;
import com.ecommerce.common.exception.BizException;
import com.ecommerce.order.entity.Order;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class AdminOrderServiceTest {

    @Autowired
    private AdminOrderService adminOrderService;

    @Test
    void testListOrdersEmpty() {
        AdminOrderQueryRequest request = new AdminOrderQueryRequest();
        request.setPageNum(1);
        request.setPageSize(10);
        var page = adminOrderService.listOrders(request);
        assertNotNull(page);
        // 可能没有订单，但不应抛异常
    }

    @Test
    void testGetOrderDetailNotFound() {
        BizException ex = assertThrows(BizException.class,
                () -> adminOrderService.getOrderDetail(99999L));
        assertEquals(404, ex.getCode());
        assertEquals("订单不存在", ex.getMessage());
    }

    @Test
    void testShipOrderNotFound() {
        BizException ex = assertThrows(BizException.class,
                () -> adminOrderService.shipOrder(99999L));
        assertEquals(404, ex.getCode());
    }

    @Test
    void testRefundOrderNotFound() {
        BizException ex = assertThrows(BizException.class,
                () -> adminOrderService.refundOrder(99999L));
        assertEquals(404, ex.getCode());
    }
}
```

- [ ] **Step 3: 创建 AdminUserServiceTest.java**

`backend/src/test/java/com/ecommerce/admin/service/AdminUserServiceTest.java`:

```java
package com.ecommerce.admin.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ecommerce.admin.dto.AdminUserQueryRequest;
import com.ecommerce.common.exception.BizException;
import com.ecommerce.user.entity.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class AdminUserServiceTest {

    @Autowired
    private AdminUserService adminUserService;

    @Test
    void testListUsers() {
        AdminUserQueryRequest request = new AdminUserQueryRequest();
        request.setPageNum(1);
        request.setPageSize(10);

        Page<User> page = adminUserService.listUsers(request);
        assertNotNull(page);
        // 验证密码已被清除
        page.getRecords().forEach(u -> assertNull(u.getPasswordHash()));
    }

    @Test
    void testListUsersByStatus() {
        AdminUserQueryRequest request = new AdminUserQueryRequest();
        request.setStatus(1);
        request.setPageNum(1);
        request.setPageSize(10);

        Page<User> page = adminUserService.listUsers(request);
        assertNotNull(page);
        page.getRecords().forEach(u -> {
            assertEquals(1, u.getStatus());
            assertNull(u.getPasswordHash());
        });
    }

    @Test
    void testGetUserDetailNotFound() {
        BizException ex = assertThrows(BizException.class,
                () -> adminUserService.getUserDetail(99999L));
        assertEquals(404, ex.getCode());
    }

    @Test
    void testGetUserDetailPasswordMasked() {
        // 查询第一个用户（应该是 admin 或已存在的用户）
        AdminUserQueryRequest request = new AdminUserQueryRequest();
        request.setPageNum(1);
        request.setPageSize(1);
        Page<User> page = adminUserService.listUsers(request);

        if (!page.getRecords().isEmpty()) {
            Long userId = page.getRecords().get(0).getId();
            User user = adminUserService.getUserDetail(userId);
            assertNotNull(user);
            assertNull(user.getPasswordHash());
            assertEquals(userId, user.getId());
        }
    }
}
```

- [ ] **Step 4: 创建 StatisticsServiceTest.java**

`backend/src/test/java/com/ecommerce/admin/service/StatisticsServiceTest.java`:

```java
package com.ecommerce.admin.service;

import com.ecommerce.admin.dto.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class StatisticsServiceTest {

    @Autowired
    private StatisticsService statisticsService;

    @Test
    void testGetOverview() {
        DashboardOverviewVO vo = statisticsService.getOverview();
        assertNotNull(vo);
        assertNotNull(vo.getTotalUsers());
        assertNotNull(vo.getTotalOrders());
        assertNotNull(vo.getTotalSales());
        assertNotNull(vo.getTodayOrders());
        assertNotNull(vo.getTodaySales());
        // 数值应 >= 0
        assertTrue(vo.getTotalUsers() >= 0);
        assertTrue(vo.getTotalOrders() >= 0);
        assertTrue(vo.getTotalSales().compareTo(BigDecimal.ZERO) >= 0);
    }

    @Test
    void testGetSalesTrend7Days() {
        List<SalesTrendVO> trend = statisticsService.getSalesTrend(7);
        assertNotNull(trend);
        assertEquals(7, trend.size());

        // 验证日期连续
        for (int i = 1; i < trend.size(); i++) {
            assertEquals(trend.get(i - 1).getDate().plusDays(1), trend.get(i).getDate());
        }

        // 验证字段非空
        trend.forEach(vo -> {
            assertNotNull(vo.getDate());
            assertNotNull(vo.getOrderCount());
            assertNotNull(vo.getSalesAmount());
        });
    }

    @Test
    void testGetSalesTrend30Days() {
        List<SalesTrendVO> trend = statisticsService.getSalesTrend(30);
        assertNotNull(trend);
        assertEquals(30, trend.size());
    }

    @Test
    void testGetSalesTrendInvalidDays() {
        // 非法天数应回退为 7
        List<SalesTrendVO> trend = statisticsService.getSalesTrend(15);
        assertEquals(7, trend.size());
    }

    @Test
    void testGetTopProducts() {
        List<TopProductVO> top = statisticsService.getTopProducts(10);
        assertNotNull(top);
        // 即使没有数据也不应报错
    }

    @Test
    void testGetOrderStatusDistribution() {
        List<OrderStatusVO> distribution = statisticsService.getOrderStatusDistribution();
        assertNotNull(distribution);
        // 验证状态名称已填充
        distribution.forEach(vo -> {
            assertNotNull(vo.getStatus());
            assertNotNull(vo.getStatusName());
            assertNotNull(vo.getCount());
        });
    }

    @Test
    void testGetUserRegistrationTrend() {
        List<UserRegistrationTrendVO> trend = statisticsService.getUserRegistrationTrend(7);
        assertNotNull(trend);
        assertEquals(7, trend.size());

        // 验证日期连续
        for (int i = 1; i < trend.size(); i++) {
            assertEquals(trend.get(i - 1).getDate().plusDays(1), trend.get(i).getDate());
        }
    }
}
```

- [ ] **Step 5: 创建 AdminControllerTest.java**

`backend/src/test/java/com/ecommerce/admin/controller/AdminControllerTest.java`:

```java
package com.ecommerce.admin.controller;

import com.ecommerce.admin.dto.AdminUserQueryRequest;
import com.ecommerce.admin.dto.AdminOrderQueryRequest;
import com.ecommerce.admin.dto.AdminProductQueryRequest;
import com.ecommerce.admin.service.*;
import com.ecommerce.auth.dto.LoginRequest;
import com.ecommerce.auth.dto.LoginResponse;
import com.ecommerce.auth.service.AuthService;
import com.ecommerce.user.mapper.UserMapper;
import com.ecommerce.user.entity.User;
import com.ecommerce.common.config.PasswordEncoderTestConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class AdminControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AuthService authService;

    @Autowired
    private UserMapper userMapper;

    private String adminToken;

    @BeforeEach
    void setUp() {
        // 确保有一个 ADMIN 用户用于测试
        User admin = userMapper.selectOne(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<User>()
                        .eq(User::getUsername, "admin_test")
        );
        if (admin == null) {
            // 手动创建 admin 用户（通过直接写数据库绕过注册流程中的角色限制）
            admin = new User();
            admin.setUsername("admin_test");
            admin.setPasswordHash("$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy"); // password: admin123
            admin.setRole("ADMIN");
            admin.setStatus(1);
            admin.setNickname("管理员");
            admin.setEmail("admin@test.com");
            userMapper.insert(admin);
        }

        // 登录获取 token
        LoginRequest loginRequest = new LoginRequest();
        loginRequest.setUsername("admin_test");
        loginRequest.setPassword("admin123");
        LoginResponse response = authService.login(loginRequest);
        adminToken = response.getAccessToken();
    }

    @Test
    void testAdminEndpointsRequireAdminRole() throws Exception {
        // 先用普通用户 token 尝试访问，应返回 403
        // 创建普通用户
        User user = userMapper.selectOne(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<User>()
                        .eq(User::getUsername, "normal_user_test")
        );
        if (user == null) {
            user = new User();
            user.setUsername("normal_user_test");
            user.setPasswordHash("$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy");
            user.setRole("USER");
            user.setStatus(1);
            user.setNickname("普通用户");
            userMapper.insert(user);
        }
        LoginRequest loginRequest = new LoginRequest();
        loginRequest.setUsername("normal_user_test");
        loginRequest.setPassword("admin123");
        LoginResponse userResponse = authService.login(loginRequest);

        String userToken = userResponse.getAccessToken();

        mockMvc.perform(get("/api/admin/users")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/admin/dashboard/overview")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void testAdminProductList() throws Exception {
        mockMvc.perform(get("/api/admin/products?pageNum=1&pageSize=10")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data").exists())
                .andExpect(jsonPath("$.data.records").isArray());
    }

    @Test
    void testAdminOrderList() throws Exception {
        mockMvc.perform(get("/api/admin/orders?pageNum=1&pageSize=10")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data").exists())
                .andExpect(jsonPath("$.data.records").isArray());
    }

    @Test
    void testAdminUserList() throws Exception {
        mockMvc.perform(get("/api/admin/users?pageNum=1&pageSize=10")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data").exists())
                .andExpect(jsonPath("$.data.records").isArray());
    }

    @Test
    void testDashboardOverview() throws Exception {
        mockMvc.perform(get("/api/admin/dashboard/overview")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.totalUsers").isNumber())
                .andExpect(jsonPath("$.data.totalOrders").isNumber())
                .andExpect(jsonPath("$.data.totalSales").isNumber())
                .andExpect(jsonPath("$.data.todayOrders").isNumber());
    }

    @Test
    void testDashboardSalesTrend() throws Exception {
        mockMvc.perform(get("/api/admin/dashboard/sales-trend?days=7")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data.length()").value(7));
    }

    @Test
    void testDashboardTopProducts() throws Exception {
        mockMvc.perform(get("/api/admin/dashboard/top-products?limit=5")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data").isArray());
    }

    @Test
    void testDashboardOrderStatus() throws Exception {
        mockMvc.perform(get("/api/admin/dashboard/order-status")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data").isArray());
    }

    @Test
    void testDashboardUserRegistrationTrend() throws Exception {
        mockMvc.perform(get("/api/admin/dashboard/user-registration-trend?days=7")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data.length()").value(7));
    }

    @Test
    void testCreateProduct() throws Exception {
        String json = """
                {
                    "name": "admin_create_test_product",
                    "categoryId": 1,
                    "description": "测试商品",
                    "price": 88.88,
                    "originalPrice": 128.88,
                    "status": 0,
                    "images": ["http://img.test/1.jpg"],
                    "skuList": [
                        {
                            "skuName": "默认规格",
                            "specs": "默认",
                            "price": 88.88,
                            "stock": 100
                        }
                    ]
                }
                """;

        mockMvc.perform(post("/api/admin/products")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data").isNumber());
    }

    @Test
    void testNoTokenReturns401() throws Exception {
        mockMvc.perform(get("/api/admin/users"))
                .andExpect(status().isUnauthorized());
    }
}
```

- [ ] **Step 6: 运行所有单元测试**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn test -Dtest="AdminProductServiceTest,AdminOrderServiceTest,AdminUserServiceTest,StatisticsServiceTest" -q
```

Expected: 所有测试通过。

- [ ] **Step 7: 运行 Controller 集成测试**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn test -Dtest=AdminControllerTest -q
```

Expected: 所有测试通过。

- [ ] **Step 8: 运行全部测试确保无回归**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn test -q
```

Expected: 全部测试通过，无回归。

- [ ] **Step 9: 启动应用并手动验证**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn spring-boot:run &
sleep 15

# 获取 admin token（需要先通过数据库创建 admin 用户）
# 用 Postman 或 curl 验证以下接口：

# 1. 登录获取 token
curl -s http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"admin_test","password":"admin123"}'

# 2. 获取仪表盘概览
curl -s http://localhost:8080/api/admin/dashboard/overview \
  -H "Authorization: Bearer <token>"

# 3. 获取销售趋势
curl -s "http://localhost:8080/api/admin/dashboard/sales-trend?days=7" \
  -H "Authorization: Bearer <token>"

# 4. 获取热销商品
curl -s "http://localhost:8080/api/admin/dashboard/top-products?limit=10" \
  -H "Authorization: Bearer <token>"

# 5. 获取订单状态分布
curl -s http://localhost:8080/api/admin/dashboard/order-status \
  -H "Authorization: Bearer <token>"

# 6. 获取商品列表（管理后台）
curl -s "http://localhost:8080/api/admin/products?pageNum=1&pageSize=10" \
  -H "Authorization: Bearer <token>"

# 7. 获取用户列表
curl -s "http://localhost:8080/api/admin/users?pageNum=1&pageSize=10" \
  -H "Authorization: Bearer <token>"

# 8. 获取订单列表
curl -s "http://localhost:8080/api/admin/orders?pageNum=1&pageSize=10" \
  -H "Authorization: Bearer <token>"

# 9. 用普通用户 token 访问 admin 接口（应返回 403）
curl -s http://localhost:8080/api/admin/dashboard/overview \
  -H "Authorization: Bearer <user_token>"
```

Expected: Admin 用户可以正常访问所有接口并返回数据；普通用户访问 admin 接口返回 403。

- [ ] **Step 10: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add backend/src/test/java/com/ecommerce/admin/
git commit -m "test: add admin module unit tests and integration tests"
```

---

## Phase 4 完成标志

- [ ] @AdminOnly 注解 + AOP 切面正常拦截非管理员请求
- [ ] 后台商品管理接口可用（CRUD + 上下架 + 删除）
- [ ] 后台订单管理接口可用（列表 + 详情 + 发货 + 退款）
- [ ] 后台用户管理接口可用（列表 + 详情 + 启用/禁用）
- [ ] 仪表盘接口返回正确统计数据（概览、趋势、排行、分布）
- [ ] 所有分页接口使用 MyBatis-Plus Page 正确分页
- [ ] SQL 聚合查询正确计算销售额、订单数、用户数
- [ ] 销售趋势/用户趋势自动填充无数据的日期
- [ ] 所有单元测试和集成测试通过
- [ ] Knife4j 文档中可见所有 /api/admin/ 接口

## API 接口汇总

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | /api/admin/products | 商品分页列表 |
| POST | /api/admin/products | 创建商品 |
| PUT | /api/admin/products/{id} | 更新商品 |
| PUT | /api/admin/products/{id}/status | 修改商品上下架状态 |
| DELETE | /api/admin/products/{id} | 删除商品 |
| GET | /api/admin/orders | 订单分页列表 |
| GET | /api/admin/orders/{id} | 订单详情 |
| PUT | /api/admin/orders/{id}/ship | 订单发货 |
| PUT | /api/admin/orders/{id}/refund | 处理退款 |
| GET | /api/admin/users | 用户分页列表 |
| GET | /api/admin/users/{id} | 用户详情 |
| PUT | /api/admin/users/{id}/status | 启用/禁用用户 |
| GET | /api/admin/dashboard/overview | 仪表盘概览 |
| GET | /api/admin/dashboard/sales-trend?days=7 | 销售趋势 |
| GET | /api/admin/dashboard/top-products?limit=10 | 热销商品排行 |
| GET | /api/admin/dashboard/order-status | 订单状态分布 |
| GET | /api/admin/dashboard/user-registration-trend?days=7 | 用户注册趋势 |

## 新增文件清单

```
backend/pom.xml                                           (MODIFY: add AOP dependency)
backend/src/main/java/com/ecommerce/common/annotation/AdminOnly.java
backend/src/main/java/com/ecommerce/common/aspect/AdminAspect.java
backend/src/main/java/com/ecommerce/admin/dto/AdminProductQueryRequest.java
backend/src/main/java/com/ecommerce/admin/dto/AdminProductRequest.java
backend/src/main/java/com/ecommerce/admin/dto/AdminProductUpdateRequest.java
backend/src/main/java/com/ecommerce/admin/dto/AdminOrderQueryRequest.java
backend/src/main/java/com/ecommerce/admin/dto/AdminUserQueryRequest.java
backend/src/main/java/com/ecommerce/admin/dto/DashboardOverviewVO.java
backend/src/main/java/com/ecommerce/admin/dto/SalesTrendVO.java
backend/src/main/java/com/ecommerce/admin/dto/TopProductVO.java
backend/src/main/java/com/ecommerce/admin/dto/OrderStatusVO.java
backend/src/main/java/com/ecommerce/admin/dto/UserRegistrationTrendVO.java
backend/src/main/java/com/ecommerce/admin/mapper/StatisticsMapper.java
backend/src/main/java/com/ecommerce/admin/service/AdminProductService.java
backend/src/main/java/com/ecommerce/admin/service/AdminOrderService.java
backend/src/main/java/com/ecommerce/admin/service/AdminUserService.java
backend/src/main/java/com/ecommerce/admin/service/StatisticsService.java
backend/src/main/java/com/ecommerce/admin/controller/AdminProductController.java
backend/src/main/java/com/ecommerce/admin/controller/AdminOrderController.java
backend/src/main/java/com/ecommerce/admin/controller/AdminUserController.java
backend/src/main/java/com/ecommerce/admin/controller/DashboardController.java
backend/src/test/java/com/ecommerce/admin/service/AdminProductServiceTest.java
backend/src/test/java/com/ecommerce/admin/service/AdminOrderServiceTest.java
backend/src/test/java/com/ecommerce/admin/service/AdminUserServiceTest.java
backend/src/test/java/com/ecommerce/admin/service/StatisticsServiceTest.java
backend/src/test/java/com/ecommerce/admin/controller/AdminControllerTest.java
```

## 下一步

Phase 4 完成后，继续执行 **Phase 5: 秒杀系统**（详细计划文件 `2026-06-01-phase5-seckill.md`）。
