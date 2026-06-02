# Phase 3: 购物车 + 订单系统 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 实现完整的购物车操作和订单系统，包括下单 -> 支付 -> 发货完整流程和订单状态机。

**Architecture:** 购物车使用 MySQL 存储（简单直接）。订单创建使用事务保证一致性（库存扣减+订单创建+订单项创建原子操作）。订单状态机使用 Integer 状态码驱动。支付使用模拟方式，支持幂等回调。

**Tech Stack:** Spring Boot 3, MyBatis-Plus 3.5.5, Spring Security, Knife4j, Lombok

**Project Root:** `D:\AppCode\langchain\ecommerce-platform`
**Backend Root:** `D:/AppCode/langchain/ecommerce-platform/backend`
**Base Package:** `com.ecommerce`

---

## 文件结构总览

```
backend/src/main/java/com/ecommerce/
  cart/
    controller/CartController.java
    dto/CartAddRequest.java
    dto/CartUpdateRequest.java
    dto/CartItemVO.java
    entity/CartItem.java
    mapper/CartMapper.java
    mapper/CartMapper.xml
    service/CartService.java
  order/
    controller/OrderController.java
    controller/PaymentController.java
    dto/CreateOrderRequest.java
    dto/OrderDetailVO.java
    dto/OrderListVO.java
    dto/PaymentRequest.java
    entity/Order.java
    entity/OrderItem.java
    entity/PaymentRecord.java
    mapper/OrderMapper.java
    mapper/OrderItemMapper.java
    mapper/PaymentRecordMapper.java
    service/OrderService.java
    service/PaymentService.java
    util/OrderNoGenerator.java
  common/
    handler/JsonTypeHandler.java        (NEW - JSON TypeHandler for MyBatis-Plus)
```

---

### Task 1: 数据库扩展 - 添加购物车/订单/支付表

**Files:**
- Modify: `ecommerce-platform/sql/schema.sql`

- [ ] **Step 1: 在 schema.sql 末尾添加四张新表**

在 `sql/schema.sql` 文件末尾追加以下内容：

```sql
-- 购物车表
CREATE TABLE IF NOT EXISTS `cart_item` (
    `id` BIGINT PRIMARY KEY AUTO_INCREMENT,
    `user_id` BIGINT NOT NULL,
    `product_id` BIGINT NOT NULL,
    `sku_id` BIGINT NOT NULL,
    `quantity` INT NOT NULL DEFAULT 1,
    `checked` TINYINT DEFAULT 1 COMMENT '1-选中 0-未选中',
    `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
    `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY `uk_user_sku` (`user_id`, `sku_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='购物车项';

-- 订单表
CREATE TABLE IF NOT EXISTS `orders` (
    `id` BIGINT PRIMARY KEY AUTO_INCREMENT,
    `order_no` VARCHAR(32) UNIQUE NOT NULL COMMENT '订单号',
    `user_id` BIGINT NOT NULL,
    `total_amount` DECIMAL(10,2) NOT NULL,
    `status` TINYINT NOT NULL DEFAULT 0 COMMENT '0-待支付 1-已支付 2-待发货 3-已发货 4-已完成 5-已取消 6-退款中 7-已退款',
    `pay_method` VARCHAR(20),
    `pay_time` DATETIME,
    `shipping_time` DATETIME,
    `finish_time` DATETIME,
    `address_snapshot` JSON,
    `remark` VARCHAR(200),
    `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
    `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX `idx_user_id` (`user_id`),
    INDEX `idx_order_no` (`order_no`),
    INDEX `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='订单表';

-- 订单项表
CREATE TABLE IF NOT EXISTS `order_item` (
    `id` BIGINT PRIMARY KEY AUTO_INCREMENT,
    `order_id` BIGINT NOT NULL,
    `product_id` BIGINT NOT NULL,
    `sku_id` BIGINT NOT NULL,
    `product_name` VARCHAR(200),
    `product_image` VARCHAR(255),
    `sku_name` VARCHAR(100),
    `quantity` INT NOT NULL,
    `unit_price` DECIMAL(10,2) NOT NULL,
    `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX `idx_order_id` (`order_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='订单项表';

-- 支付记录表
CREATE TABLE IF NOT EXISTS `payment_record` (
    `id` BIGINT PRIMARY KEY AUTO_INCREMENT,
    `order_id` BIGINT NOT NULL,
    `payment_no` VARCHAR(64) UNIQUE NOT NULL,
    `payment_method` VARCHAR(20) NOT NULL COMMENT 'ALIPAY/WX_PAY/MOCK',
    `amount` DECIMAL(10,2) NOT NULL,
    `status` TINYINT DEFAULT 0 COMMENT '0-待支付 1-成功 2-失败',
    `pay_time` DATETIME,
    `callback_data` JSON,
    `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
    `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX `idx_order_id` (`order_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='支付记录表';
```

- [ ] **Step 2: 执行 SQL 建表**

```bash
docker exec -i ecommerce-mysql mysql -uroot -proot123456 ecommerce < D:/AppCode/langchain/ecommerce-platform/sql/schema.sql
```

- [ ] **Step 3: 验证建表**

```bash
docker exec ecommerce-mysql mysql -uroot -proot123456 -e "USE ecommerce; SHOW TABLES;"
```

Expected: 输出包含 `cart_item`, `orders`, `order_item`, `payment_record` 四张新表。

- [ ] **Step 4: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add sql/schema.sql
git commit -m "feat: add cart_item, orders, order_item, payment_record tables"
```

---

### Task 2: JSON TypeHandler + 购物车实体/Mapper/Service/Controller

**Files:**
- Create: `backend/src/main/java/com/ecommerce/common/handler/JsonTypeHandler.java`
- Create: `backend/src/main/java/com/ecommerce/cart/entity/CartItem.java`
- Create: `backend/src/main/java/com/ecommerce/cart/dto/CartAddRequest.java`
- Create: `backend/src/main/java/com/ecommerce/cart/dto/CartUpdateRequest.java`
- Create: `backend/src/main/java/com/ecommerce/cart/dto/CartItemVO.java`
- Create: `backend/src/main/java/com/ecommerce/cart/mapper/CartMapper.java`
- Create: `backend/src/main/java/com/ecommerce/cart/mapper/CartMapper.xml`
- Create: `backend/src/main/java/com/ecommerce/cart/service/CartService.java`
- Create: `backend/src/main/java/com/ecommerce/cart/controller/CartController.java`

- [ ] **Step 1: 创建 JsonTypeHandler.java**

```java
package com.ecommerce.common.handler;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.ibatis.type.BaseTypeHandler;
import org.apache.ibatis.type.JdbcType;
import org.apache.ibatis.type.MappedJdbcTypes;
import org.apache.ibatis.type.MappedTypes;

import java.sql.CallableStatement;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

@MappedTypes(Object.class)
@MappedJdbcTypes(JdbcType.VARCHAR)
public class JsonTypeHandler extends BaseTypeHandler<Object> {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Override
    public void setNonNullParameter(PreparedStatement ps, int i, Object parameter, JdbcType jdbcType) throws SQLException {
        try {
            ps.setString(i, MAPPER.writeValueAsString(parameter));
        } catch (JsonProcessingException e) {
            throw new SQLException("Error converting object to JSON string", e);
        }
    }

    @Override
    public Object getNullableResult(ResultSet rs, String columnName) throws SQLException {
        String json = rs.getString(columnName);
        return parseJson(json);
    }

    @Override
    public Object getNullableResult(ResultSet rs, int columnIndex) throws SQLException {
        String json = rs.getString(columnIndex);
        return parseJson(json);
    }

    @Override
    public Object getNullableResult(CallableStatement cs, int columnIndex) throws SQLException {
        String json = cs.getString(columnIndex);
        return parseJson(json);
    }

    private Object parseJson(String json) {
        if (json == null || json.isEmpty()) {
            return null;
        }
        try {
            return MAPPER.readValue(json, Object.class);
        } catch (JsonProcessingException e) {
            throw new RuntimeException("Error parsing JSON string: " + json, e);
        }
    }
}
```

- [ ] **Step 2: 创建 CartItem.java**

```java
package com.ecommerce.cart.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("cart_item")
public class CartItem {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private Long productId;

    private Long skuId;

    private Integer quantity;

    /** 1-选中 0-未选中 */
    private Integer checked;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
```

- [ ] **Step 3: 创建 CartAddRequest.java**

```java
package com.ecommerce.cart.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class CartAddRequest {

    @NotNull(message = "商品ID不能为空")
    private Long productId;

    @NotNull(message = "SKU ID不能为空")
    private Long skuId;

    @Min(value = 1, message = "数量至少为1")
    private Integer quantity;
}
```

- [ ] **Step 4: 创建 CartUpdateRequest.java**

```java
package com.ecommerce.cart.dto;

import jakarta.validation.constraints.Min;
import lombok.Data;

@Data
public class CartUpdateRequest {

    @Min(value = 1, message = "数量至少为1")
    private Integer quantity;

    /** 1-选中 0-未选中 */
    private Integer checked;
}
```

- [ ] **Step 5: 创建 CartItemVO.java**

购物车列表需要展示商品和 SKU 信息，定义 VO 聚合查询结果。

```java
package com.ecommerce.cart.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class CartItemVO {

    private Long id;
    private Long productId;
    private Long skuId;
    private Integer quantity;
    private Integer checked;

    /** 商品名称 */
    private String productName;

    /** 商品主图 */
    private String productImage;

    /** SKU 名称（如：红色/XL） */
    private String skuName;

    /** SKU 单价 */
    private BigDecimal skuPrice;

    /** SKU 库存 */
    private Integer skuStock;

    /** 商品是否在售 1-上架 0-下架 */
    private Integer productStatus;

    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
```

- [ ] **Step 6: 创建 CartMapper.java**

```java
package com.ecommerce.cart.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ecommerce.cart.dto.CartItemVO;
import com.ecommerce.cart.entity.CartItem;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface CartMapper extends BaseMapper<CartItem> {

    /**
     * 查询购物车列表，关联商品和SKU信息
     */
    List<CartItemVO> selectCartItemList(@Param("userId") Long userId);
}
```

- [ ] **Step 7: 创建 CartMapper.xml**

```xml
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE mapper PUBLIC "-//mybatis.org//DTD Mapper 3.0//EN" "http://mybatis.org/dtd/mybatis-3-mapper.dtd">
<mapper namespace="com.ecommerce.cart.mapper.CartMapper">

    <select id="selectCartItemList" resultType="com.ecommerce.cart.dto.CartItemVO">
        SELECT
            c.id,
            c.user_id AS userId,
            c.product_id AS productId,
            c.sku_id AS skuId,
            c.quantity,
            c.checked,
            c.create_time AS createTime,
            c.update_time AS updateTime,
            p.name AS productName,
            p.image AS productImage,
            p.status AS productStatus,
            s.name AS skuName,
            s.price AS skuPrice,
            s.stock AS skuStock
        FROM cart_item c
        LEFT JOIN product p ON c.product_id = p.id
        LEFT JOIN product_sku s ON c.sku_id = s.id
        WHERE c.user_id = #{userId}
        ORDER BY c.create_time DESC
    </select>

</mapper>
```

- [ ] **Step 8: 创建 CartService.java**

```java
package com.ecommerce.cart.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.ecommerce.cart.dto.CartAddRequest;
import com.ecommerce.cart.dto.CartItemVO;
import com.ecommerce.cart.dto.CartUpdateRequest;
import com.ecommerce.cart.entity.CartItem;
import com.ecommerce.cart.mapper.CartMapper;
import com.ecommerce.common.exception.BizException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CartService {

    private final CartMapper cartMapper;

    /**
     * 添加商品到购物车。如果已存在相同SKU，则累加数量。
     */
    @Transactional
    public void addToCart(Long userId, CartAddRequest request) {
        CartItem existing = cartMapper.selectOne(
                new LambdaQueryWrapper<CartItem>()
                        .eq(CartItem::getUserId, userId)
                        .eq(CartItem::getSkuId, request.getSkuId())
        );
        if (existing != null) {
            existing.setQuantity(existing.getQuantity() + (request.getQuantity() != null ? request.getQuantity() : 1));
            cartMapper.updateById(existing);
        } else {
            CartItem cartItem = new CartItem();
            cartItem.setUserId(userId);
            cartItem.setProductId(request.getProductId());
            cartItem.setSkuId(request.getSkuId());
            cartItem.setQuantity(request.getQuantity() != null ? request.getQuantity() : 1);
            cartItem.setChecked(1);
            cartMapper.insert(cartItem);
        }
    }

    /**
     * 更新购物车项数量或选中状态
     */
    public void updateCartItem(Long userId, Long cartItemId, CartUpdateRequest request) {
        CartItem existing = cartMapper.selectById(cartItemId);
        if (existing == null || !existing.getUserId().equals(userId)) {
            throw new BizException(404, "购物车项不存在");
        }

        if (request.getQuantity() != null) {
            existing.setQuantity(request.getQuantity());
        }
        if (request.getChecked() != null) {
            existing.setChecked(request.getChecked());
        }

        cartMapper.updateById(existing);
    }

    /**
     * 删除购物车项（支持批量）
     */
    @Transactional
    public void deleteCartItems(Long userId, List<Long> cartItemIds) {
        cartMapper.delete(
                new LambdaQueryWrapper<CartItem>()
                        .eq(CartItem::getUserId, userId)
                        .in(CartItem::getId, cartItemIds)
        );
    }

    /**
     * 全选/全不选
     */
    public void toggleAllChecked(Long userId, Integer checked) {
        cartMapper.update(null,
                new LambdaUpdateWrapper<CartItem>()
                        .eq(CartItem::getUserId, userId)
                        .set(CartItem::getChecked, checked)
        );
    }

    /**
     * 查询购物车列表（含商品和SKU信息）
     */
    public List<CartItemVO> listCartItems(Long userId) {
        return cartMapper.selectCartItemList(userId);
    }

    /**
     * 根据ID列表查询购物车项（用于下单校验）
     */
    public List<CartItem> listByIds(Long userId, List<Long> cartItemIds) {
        return cartMapper.selectList(
                new LambdaQueryWrapper<CartItem>()
                        .eq(CartItem::getUserId, userId)
                        .in(CartItem::getId, cartItemIds)
        );
    }

    /**
     * 删除已购买的购物车项
     */
    @Transactional
    public void removeCheckedItems(Long userId, List<Long> cartItemIds) {
        if (cartItemIds != null && !cartItemIds.isEmpty()) {
            cartMapper.delete(
                    new LambdaQueryWrapper<CartItem>()
                            .eq(CartItem::getUserId, userId)
                            .in(CartItem::getId, cartItemIds)
            );
        }
    }
}
```

- [ ] **Step 9: 创建 CartController.java**

```java
package com.ecommerce.cart.controller;

import com.ecommerce.cart.dto.CartAddRequest;
import com.ecommerce.cart.dto.CartItemVO;
import com.ecommerce.cart.dto.CartUpdateRequest;
import com.ecommerce.cart.service.CartService;
import com.ecommerce.common.result.Result;
import com.ecommerce.security.SecurityUserDetails;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/cart")
@RequiredArgsConstructor
public class CartController {

    private final CartService cartService;

    /**
     * 获取购物车列表
     */
    @GetMapping
    public Result<List<CartItemVO>> list(@AuthenticationPrincipal SecurityUserDetails userDetails) {
        return Result.success(cartService.listCartItems(userDetails.getUserId()));
    }

    /**
     * 添加商品到购物车
     */
    @PostMapping
    public Result<Void> add(@AuthenticationPrincipal SecurityUserDetails userDetails,
                           @Valid @RequestBody CartAddRequest request) {
        cartService.addToCart(userDetails.getUserId(), request);
        return Result.success();
    }

    /**
     * 更新购物车项（数量/选中状态）
     */
    @PutMapping("/{id}")
    public Result<Void> update(@AuthenticationPrincipal SecurityUserDetails userDetails,
                               @PathVariable Long id,
                               @RequestBody CartUpdateRequest request) {
        cartService.updateCartItem(userDetails.getUserId(), id, request);
        return Result.success();
    }

    /**
     * 删除购物车项（支持批量）
     */
    @DeleteMapping
    public Result<Void> delete(@AuthenticationPrincipal SecurityUserDetails userDetails,
                               @RequestBody List<Long> ids) {
        cartService.deleteCartItems(userDetails.getUserId(), ids);
        return Result.success();
    }

    /**
     * 全选/全不选
     */
    @PutMapping("/checkAll")
    public Result<Void> checkAll(@AuthenticationPrincipal SecurityUserDetails userDetails,
                                @RequestParam Integer checked) {
        if (checked != 0 && checked != 1) {
            return Result.error(400, "checked参数只能为0或1");
        }
        cartService.toggleAllChecked(userDetails.getUserId(), checked);
        return Result.success();
    }
}
```

- [ ] **Step 10: 验证编译**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn compile -q
```

Expected: 编译成功。

- [ ] **Step 11: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add backend/src/main/java/com/ecommerce/common/handler/ backend/src/main/java/com/ecommerce/cart/
git commit -m "feat: add JSON TypeHandler, cart entity/mapper/service/controller"
```

---

### Task 3: 订单号生成器

**Files:**
- Create: `backend/src/main/java/com/ecommerce/order/util/OrderNoGenerator.java`

- [ ] **Step 1: 创建 OrderNoGenerator.java**

```java
package com.ecommerce.order.util;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 订单号生成器
 * 格式: yyyyMMddHHmmss + 6位自增序列号
 * 例: 20260601143022100001
 */
public class OrderNoGenerator {

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private static final int MAX_SEQUENCE = 999999;

    private static final AtomicInteger SEQUENCE = new AtomicInteger(0);

    private static String lastTimestamp = "";

    private OrderNoGenerator() {
    }

    /**
     * 生成唯一订单号
     */
    public static synchronized String generate() {
        String timestamp = LocalDateTime.now().format(FORMATTER);

        if (!timestamp.equals(lastTimestamp)) {
            lastTimestamp = timestamp;
            SEQUENCE.set(0);
        }

        int seq = SEQUENCE.incrementAndGet();
        if (seq > MAX_SEQUENCE) {
            seq = 1;
            SEQUENCE.set(1);
        }

        return timestamp + String.format("%06d", seq);
    }
}
```

- [ ] **Step 2: 验证编译**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn compile -q
```

- [ ] **Step 3: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add backend/src/main/java/com/ecommerce/order/util/
git commit -m "feat: add OrderNoGenerator utility"
```

---

### Task 4: 订单实体 + 订单项实体 + 支付记录实体 + Mapper

**Files:**
- Create: `backend/src/main/java/com/ecommerce/order/entity/Order.java`
- Create: `backend/src/main/java/com/ecommerce/order/entity/OrderItem.java`
- Create: `backend/src/main/java/com/ecommerce/order/entity/PaymentRecord.java`
- Create: `backend/src/main/java/com/ecommerce/order/mapper/OrderMapper.java`
- Create: `backend/src/main/java/com/ecommerce/order/mapper/OrderItemMapper.java`
- Create: `backend/src/main/java/com/ecommerce/order/mapper/PaymentRecordMapper.java`

- [ ] **Step 1: 创建 Order.java**

```java
package com.ecommerce.order.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.ecommerce.common.handler.JsonTypeHandler;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName(value = "orders", autoResultMap = true)
public class Order {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String orderNo;

    private Long userId;

    private BigDecimal totalAmount;

    /**
     * 0-待支付 1-已支付 2-待发货 3-已发货 4-已完成 5-已取消 6-退款中 7-已退款
     */
    private Integer status;

    private String payMethod;

    private LocalDateTime payTime;

    private LocalDateTime shippingTime;

    private LocalDateTime finishTime;

    @TableField(typeHandler = JsonTypeHandler.class)
    private Object addressSnapshot;

    private String remark;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
```

- [ ] **Step 2: 创建 OrderItem.java**

```java
package com.ecommerce.order.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("order_item")
public class OrderItem {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long orderId;

    private Long productId;

    private Long skuId;

    private String productName;

    private String productImage;

    private String skuName;

    private Integer quantity;

    private BigDecimal unitPrice;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
```

- [ ] **Step 3: 创建 PaymentRecord.java**

```java
package com.ecommerce.order.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.ecommerce.common.handler.JsonTypeHandler;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName(value = "payment_record", autoResultMap = true)
public class PaymentRecord {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long orderId;

    private String paymentNo;

    /** ALIPAY / WX_PAY / MOCK */
    private String paymentMethod;

    private BigDecimal amount;

    /** 0-待支付 1-成功 2-失败 */
    private Integer status;

    private LocalDateTime payTime;

    @TableField(typeHandler = JsonTypeHandler.class)
    private Object callbackData;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
```

- [ ] **Step 4: 创建 OrderMapper.java**

```java
package com.ecommerce.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ecommerce.order.entity.Order;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface OrderMapper extends BaseMapper<Order> {
}
```

- [ ] **Step 5: 创建 OrderItemMapper.java**

```java
package com.ecommerce.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ecommerce.order.entity.OrderItem;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface OrderItemMapper extends BaseMapper<OrderItem> {
}
```

- [ ] **Step 6: 创建 PaymentRecordMapper.java**

```java
package com.ecommerce.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ecommerce.order.entity.PaymentRecord;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface PaymentRecordMapper extends BaseMapper<PaymentRecord> {
}
```

- [ ] **Step 7: 验证编译**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn compile -q
```

- [ ] **Step 8: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add backend/src/main/java/com/ecommerce/order/entity/ backend/src/main/java/com/ecommerce/order/mapper/
git commit -m "feat: add Order, OrderItem, PaymentRecord entities and mappers"
```

---

### Task 5: 创建订单 - OrderService.createOrder()

**Files:**
- Create: `backend/src/main/java/com/ecommerce/order/dto/CreateOrderRequest.java`
- Create: `backend/src/main/java/com/ecommerce/order/dto/OrderListVO.java`
- Create: `backend/src/main/java/com/ecommerce/order/dto/OrderDetailVO.java`
- Create: `backend/src/main/java/com/ecommerce/order/service/OrderService.java`

This is the core task. Order creation MUST be transactional with atomic stock deduction.

- [ ] **Step 1: 创建 CreateOrderRequest.java**

```java
package com.ecommerce.order.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

@Data
public class CreateOrderRequest {

    /** 购物车项ID列表，只结算选中项 */
    @NotNull(message = "购物车项不能为空")
    private List<Long> cartItemIds;

    /** 收货地址ID */
    @NotNull(message = "收货地址不能为空")
    private Long addressId;

    /** 备注 */
    private String remark;
}
```

- [ ] **Step 2: 创建 OrderListVO.java**

```java
package com.ecommerce.order.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class OrderListVO {

    private Long id;
    private String orderNo;
    private BigDecimal totalAmount;
    private Integer status;

    /** 状态文本 */
    private String statusText;

    private LocalDateTime createTime;
}
```

- [ ] **Step 3: 创建 OrderDetailVO.java**

```java
package com.ecommerce.order.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class OrderDetailVO {

    private Long id;
    private String orderNo;
    private BigDecimal totalAmount;
    private Integer status;
    private String statusText;
    private String payMethod;
    private LocalDateTime payTime;
    private LocalDateTime shippingTime;
    private LocalDateTime finishTime;
    private Object addressSnapshot;
    private String remark;
    private LocalDateTime createTime;

    /** 订单项列表 */
    private List<OrderItemVO> orderItems;

    @Data
    public static class OrderItemVO {
        private Long id;
        private Long productId;
        private Long skuId;
        private String productName;
        private String productImage;
        private String skuName;
        private Integer quantity;
        private BigDecimal unitPrice;
        private BigDecimal totalPrice;
    }
}
```

- [ ] **Step 4: 创建 OrderService.java**

这是最核心的类，包含订单创建、取消、查询等全部业务逻辑。

```java
package com.ecommerce.order.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ecommerce.cart.entity.CartItem;
import com.ecommerce.cart.service.CartService;
import com.ecommerce.common.exception.BizException;
import com.ecommerce.order.dto.CreateOrderRequest;
import com.ecommerce.order.dto.OrderDetailVO;
import com.ecommerce.order.dto.OrderListVO;
import com.ecommerce.order.entity.Order;
import com.ecommerce.order.entity.OrderItem;
import com.ecommerce.order.entity.ProductSku;
import com.ecommerce.order.mapper.OrderItemMapper;
import com.ecommerce.order.mapper.OrderMapper;
import com.ecommerce.order.util.OrderNoGenerator;
import com.ecommerce.user.entity.UserAddress;
import com.ecommerce.user.service.AddressService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final CartService cartService;
    private final AddressService addressService;
    private final com.ecommerce.product.service.ProductSkuService productSkuService;
    private final com.ecommerce.product.service.ProductService productService;

    /** 订单状态常量 */
    public static final int STATUS_PENDING_PAY = 0;
    public static final int STATUS_PAID = 1;
    public static final int STATUS_PENDING_SHIP = 2;
    public static final int STATUS_SHIPPED = 3;
    public static final int STATUS_COMPLETED = 4;
    public static final int STATUS_CANCELLED = 5;
    public static final int STATUS_REFUNDING = 6;
    public static final int STATUS_REFUNDED = 7;

    /** 状态码 -> 状态文本 */
    private static final Map<Integer, String> STATUS_TEXT_MAP = Map.ofEntries(
            Map.entry(0, "待支付"),
            Map.entry(1, "已支付"),
            Map.entry(2, "待发货"),
            Map.entry(3, "已发货"),
            Map.entry(4, "已完成"),
            Map.entry(5, "已取消"),
            Map.entry(6, "退款中"),
            Map.entry(7, "已退款")
    );

    public static String getStatusText(Integer status) {
        return STATUS_TEXT_MAP.getOrDefault(status, "未知");
    }

    /**
     * 创建订单 - 事务保证原子性
     * 步骤:
     * 1. 校验购物车项
     * 2. 校验收货地址
     * 3. 校验商品/SKU 状态和库存
     * 4. 扣减 SKU 库存（乐观锁）
     * 5. 创建订单 + 订单项
     * 6. 清除已购买的购物车项
     */
    @Transactional(rollbackFor = Exception.class)
    public Order createOrder(Long userId, CreateOrderRequest request) {
        // 1. 查询购物车项
        List<CartItem> cartItems = cartService.listByIds(userId, request.getCartItemIds());
        if (cartItems.isEmpty()) {
            throw new BizException(400, "购物车项不存在");
        }
        // 校验是否所有项都属于当前用户且已选中
        for (CartItem item : cartItems) {
            if (!item.getUserId().equals(userId)) {
                throw new BizException(403, "购物车项不属于当前用户");
            }
            if (item.getChecked() == null || item.getChecked() != 1) {
                throw new BizException(400, "购物车项未选中，请先勾选要结算的商品");
            }
        }

        // 2. 校验收货地址
        UserAddress address = addressService.getById(request.getAddressId());
        if (address == null || !address.getUserId().equals(userId)) {
            throw new BizException(400, "收货地址不存在");
        }

        // 3. 校验商品/SKU 状态和库存，计算总金额
        BigDecimal totalAmount = BigDecimal.ZERO;
        List<OrderItem> orderItems = new ArrayList<>();

        for (CartItem cartItem : cartItems) {
            // 查询 SKU（加锁，防止并发扣减）
            ProductSku sku = productSkuService.getByIdForUpdate(cartItem.getSkuId());
            if (sku == null) {
                throw new BizException(404, "商品SKU不存在: " + cartItem.getSkuId());
            }
            if (sku.getStock() < cartItem.getQuantity()) {
                throw new BizException(400, "商品库存不足: " + sku.getName());
            }

            // 查询商品信息（用于快照）
            var product = productService.getById(cartItem.getProductId());
            if (product == null || product.getStatus() != 1) {
                throw new BizException(400, "商品已下架: " + cartItem.getProductId());
            }

            // 4. 扣减库存（乐观锁）
            int updated = productSkuService.deductStock(cartItem.getSkuId(), cartItem.getQuantity());
            if (updated == 0) {
                throw new BizException(400, "扣减库存失败，请重试: " + sku.getName());
            }

            // 构建订单项
            OrderItem orderItem = new OrderItem();
            orderItem.setProductId(cartItem.getProductId());
            orderItem.setSkuId(cartItem.getSkuId());
            orderItem.setProductName(product.getName());
            orderItem.setProductImage(product.getImage());
            orderItem.setSkuName(sku.getName());
            orderItem.setQuantity(cartItem.getQuantity());
            orderItem.setUnitPrice(sku.getPrice());

            BigDecimal itemTotal = sku.getPrice().multiply(BigDecimal.valueOf(cartItem.getQuantity()));
            totalAmount = totalAmount.add(itemTotal);

            orderItems.add(orderItem);
        }

        // 5. 创建订单
        Order order = new Order();
        order.setOrderNo(OrderNoGenerator.generate());
        order.setUserId(userId);
        order.setTotalAmount(totalAmount);
        order.setStatus(STATUS_PENDING_PAY);
        order.setRemark(request.getRemark());

        // 快照收货地址
        order.setAddressSnapshot(buildAddressSnapshot(address));

        orderMapper.insert(order);

        // 保存订单项
        for (OrderItem orderItem : orderItems) {
            orderItem.setOrderId(order.getId());
            orderItemMapper.insert(orderItem);
        }

        // 6. 清除已购买的购物车项
        List<Long> purchasedIds = cartItems.stream().map(CartItem::getId).collect(Collectors.toList());
        cartService.removeCheckedItems(userId, purchasedIds);

        return order;
    }

    /**
     * 取消订单（仅待支付状态可取消）
     */
    @Transactional(rollbackFor = Exception.class)
    public void cancelOrder(Long userId, Long orderId) {
        Order order = orderMapper.selectById(orderId);
        if (order == null) {
            throw new BizException(404, "订单不存在");
        }
        if (!order.getUserId().equals(userId)) {
            throw new BizException(403, "无权操作此订单");
        }
        if (order.getStatus() != STATUS_PENDING_PAY) {
            throw new BizException(400, "只有待支付状态的订单才能取消");
        }

        // 恢复 SKU 库存
        List<OrderItem> items = orderItemMapper.selectList(
                new LambdaQueryWrapper<OrderItem>().eq(OrderItem::getOrderId, orderId)
        );
        for (OrderItem item : items) {
            productSkuService.addStock(item.getSkuId(), item.getQuantity());
        }

        // 更新订单状态
        order.setStatus(STATUS_CANCELLED);
        orderMapper.updateById(order);
    }

    /**
     * 管理员发货（状态 1/2 -> 3）
     */
    @Transactional(rollbackFor = Exception.class)
    public void shipOrder(Long orderId) {
        Order order = orderMapper.selectById(orderId);
        if (order == null) {
            throw new BizException(404, "订单不存在");
        }
        if (order.getStatus() != STATUS_PAID && order.getStatus() != STATUS_PENDING_SHIP) {
            throw new BizException(400, "只有已支付/待发货状态的订单才能发货");
        }

        order.setStatus(STATUS_SHIPPED);
        order.setShippingTime(LocalDateTime.now());
        orderMapper.updateById(order);
    }

    /**
     * 确认收货/完成订单（状态 3 -> 4）
     */
    @Transactional(rollbackFor = Exception.class)
    public void completeOrder(Long userId, Long orderId) {
        Order order = orderMapper.selectById(orderId);
        if (order == null) {
            throw new BizException(404, "订单不存在");
        }
        if (!order.getUserId().equals(userId)) {
            throw new BizException(403, "无权操作此订单");
        }
        if (order.getStatus() != STATUS_SHIPPED) {
            throw new BizException(400, "只有已发货状态的订单才能确认收货");
        }

        order.setStatus(STATUS_COMPLETED);
        order.setFinishTime(LocalDateTime.now());
        orderMapper.updateById(order);
    }

    /**
     * 订单列表（分页 + 状态筛选）
     */
    public com.ecommerce.common.result.PageResult<OrderListVO> listOrders(Long userId, Integer status, int page, int size) {
        LambdaQueryWrapper<Order> wrapper = new LambdaQueryWrapper<Order>()
                .eq(Order::getUserId, userId);
        if (status != null && status >= 0) {
            wrapper.eq(Order::getStatus, status);
        }
        wrapper.orderByDesc(Order::getCreateTime);

        Page<Order> orderPage = orderMapper.selectPage(new Page<>(page, size), wrapper);

        List<OrderListVO> voList = orderPage.getRecords().stream().map(order -> {
            OrderListVO vo = new OrderListVO();
            vo.setId(order.getId());
            vo.setOrderNo(order.getOrderNo());
            vo.setTotalAmount(order.getTotalAmount());
            vo.setStatus(order.getStatus());
            vo.setStatusText(getStatusText(order.getStatus()));
            vo.setCreateTime(order.getCreateTime());
            return vo;
        }).collect(Collectors.toList());

        return new com.ecommerce.common.result.PageResult<>(
                voList, orderPage.getTotal(), orderPage.getCurrent(), orderPage.getSize()
        );
    }

    /**
     * 订单详情（含订单项）
     */
    public OrderDetailVO getOrderDetail(Long userId, Long orderId) {
        Order order = orderMapper.selectById(orderId);
        if (order == null) {
            throw new BizException(404, "订单不存在");
        }
        if (!order.getUserId().equals(userId)) {
            throw new BizException(403, "无权查看此订单");
        }

        List<OrderItem> items = orderItemMapper.selectList(
                new LambdaQueryWrapper<OrderItem>().eq(OrderItem::getOrderId, orderId)
        );

        OrderDetailVO vo = new OrderDetailVO();
        vo.setId(order.getId());
        vo.setOrderNo(order.getOrderNo());
        vo.setTotalAmount(order.getTotalAmount());
        vo.setStatus(order.getStatus());
        vo.setStatusText(getStatusText(order.getStatus()));
        vo.setPayMethod(order.getPayMethod());
        vo.setPayTime(order.getPayTime());
        vo.setShippingTime(order.getShippingTime());
        vo.setFinishTime(order.getFinishTime());
        vo.setAddressSnapshot(order.getAddressSnapshot());
        vo.setRemark(order.getRemark());
        vo.setCreateTime(order.getCreateTime());

        List<OrderDetailVO.OrderItemVO> itemVOs = items.stream().map(item -> {
            OrderDetailVO.OrderItemVO itemVO = new OrderDetailVO.OrderItemVO();
            itemVO.setId(item.getId());
            itemVO.setProductId(item.getProductId());
            itemVO.setSkuId(item.getSkuId());
            itemVO.setProductName(item.getProductName());
            itemVO.setProductImage(item.getProductImage());
            itemVO.setSkuName(item.getSkuName());
            itemVO.setQuantity(item.getQuantity());
            itemVO.setUnitPrice(item.getUnitPrice());
            itemVO.setTotalPrice(item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity())));
            return itemVO;
        }).collect(Collectors.toList());

        vo.setOrderItems(itemVOs);

        return vo;
    }

    /**
     * 根据 ID 查询订单（内部使用）
     */
    public Order getOrderById(Long orderId) {
        return orderMapper.selectById(orderId);
    }

    /**
     * 更新订单状态（内部使用）
     */
    public void updateOrderStatus(Long orderId, Integer status) {
        orderMapper.update(null,
                new LambdaUpdateWrapper<Order>()
                        .eq(Order::getId, orderId)
                        .set(Order::getStatus, status)
        );
    }

    /**
     * 根据订单号查询订单
     */
    public Order getByOrderNo(String orderNo) {
        return orderMapper.selectOne(
                new LambdaQueryWrapper<Order>().eq(Order::getOrderNo, orderNo)
        );
    }

    /**
     * 构建地址快照（存入 JSON 字段）
     */
    private Map<String, String> buildAddressSnapshot(UserAddress address) {
        return Map.of(
                "receiverName", address.getReceiverName(),
                "phone", address.getPhone(),
                "province", address.getProvince(),
                "city", address.getCity(),
                "district", address.getDistrict(),
                "detail", address.getDetail()
        );
    }
}
```

**注意:** 上面的 OrderService 依赖 `ProductSkuService.getByIdForUpdate()` 和 `ProductSkuService.deductStock()` 方法。这些方法需要在 Phase 2 的 `ProductSkuService` 中添加。如果 Phase 2 尚未实现这些方法，请在 Task 6 中先添加它们。

- [ ] **Step 5: 验证编译**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn compile -q
```

如果编译失败，说明 Phase 2 的 ProductSkuService 缺少 `getByIdForUpdate` 和 `deductStock` 方法，需要先完成 Step 6。

- [ ] **Step 6: 在 ProductSkuService 中添加库存操作方法**

在 `backend/src/main/java/com/ecommerce/product/service/ProductSkuService.java` 中添加以下方法（如果尚不存在）：

```java
/**
 * 查询SKU（带行锁，用于下单扣减库存）
 */
public ProductSku getByIdForUpdate(Long skuId) {
    return skuMapper.selectOne(
            new LambdaQueryWrapper<ProductSku>()
                    .eq(ProductSku::getId, skuId)
                    .last("FOR UPDATE")
    );
}

/**
 * 扣减库存（乐观锁方式）
 * @return 影响行数，0表示库存不足或已变更
 */
public int deductStock(Long skuId, int quantity) {
    return skuMapper.update(null,
            new LambdaUpdateWrapper<ProductSku>()
                    .eq(ProductSku::getId, skuId)
                    .ge(ProductSku::getStock, quantity)
                    .setSql("stock = stock - " + quantity)
    );
}

/**
 * 增加库存（取消订单恢复）
 */
public void addStock(Long skuId, int quantity) {
    skuMapper.update(null,
            new LambdaUpdateWrapper<ProductSku>()
                    .eq(ProductSku::getId, skuId)
                    .setSql("stock = stock + " + quantity)
    );
}
```

- [ ] **Step 7: 重新验证编译**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn compile -q
```

Expected: 编译成功。

- [ ] **Step 8: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add backend/src/main/java/com/ecommerce/order/dto/ backend/src/main/java/com/ecommerce/order/service/OrderService.java
git commit -m "feat: add OrderService with createOrder, cancelOrder, order queries"
```

---

### Task 6: 支付模拟 - PaymentService + PaymentController

**Files:**
- Create: `backend/src/main/java/com/ecommerce/order/dto/PaymentRequest.java`
- Create: `backend/src/main/java/com/ecommerce/order/service/PaymentService.java`
- Create: `backend/src/main/java/com/ecommerce/order/controller/PaymentController.java`
- Create: `backend/src/main/java/com/ecommerce/order/controller/OrderController.java`

- [ ] **Step 1: 创建 PaymentRequest.java**

```java
package com.ecommerce.order.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class PaymentRequest {

    @NotNull(message = "订单ID不能为空")
    private Long orderId;

    /** 支付方式: ALIPAY / WX_PAY / MOCK */
    @NotNull(message = "支付方式不能为空")
    private String paymentMethod;
}
```

- [ ] **Step 2: 创建 PaymentService.java**

支付服务包含创建支付记录和模拟支付回调。回调必须幂等。

```java
package com.ecommerce.order.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ecommerce.common.exception.BizException;
import com.ecommerce.order.entity.Order;
import com.ecommerce.order.entity.PaymentRecord;
import com.ecommerce.order.mapper.PaymentRecordMapper;
import com.ecommerce.order.util.OrderNoGenerator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentService {

    private final PaymentRecordMapper paymentRecordMapper;
    private final OrderService orderService;

    /**
     * 创建支付记录
     */
    @Transactional(rollbackFor = Exception.class)
    public PaymentRecord createPayment(Long userId, Long orderId, String paymentMethod) {
        Order order = orderService.getOrderById(orderId);
        if (order == null) {
            throw new BizException(404, "订单不存在");
        }
        if (!order.getUserId().equals(userId)) {
            throw new BizException(403, "无权操作此订单");
        }
        if (order.getStatus() != OrderService.STATUS_PENDING_PAY) {
            throw new BizException(400, "订单状态不正确，无法支付");
        }

        // 检查是否已有待支付的支付记录
        PaymentRecord existing = paymentRecordMapper.selectOne(
                new LambdaQueryWrapper<PaymentRecord>()
                        .eq(PaymentRecord::getOrderId, orderId)
                        .eq(PaymentRecord::getStatus, 0)
        );
        if (existing != null) {
            return existing;
        }

        PaymentRecord paymentRecord = new PaymentRecord();
        paymentRecord.setOrderId(orderId);
        paymentRecord.setPaymentNo(OrderNoGenerator.generate());
        paymentRecord.setPaymentMethod(paymentMethod);
        paymentRecord.setAmount(order.getTotalAmount());
        paymentRecord.setStatus(0); // 待支付

        paymentRecordMapper.insert(paymentRecord);

        return paymentRecord;
    }

    /**
     * 模拟支付成功回调（幂等）
     * 重复调用不会改变状态
     */
    @Transactional(rollbackFor = Exception.class)
    public void mockPayCallback(String paymentNo) {
        PaymentRecord paymentRecord = paymentRecordMapper.selectOne(
                new LambdaQueryWrapper<PaymentRecord>()
                        .eq(PaymentRecord::getPaymentNo, paymentNo)
        );
        if (paymentRecord == null) {
            throw new BizException(404, "支付记录不存在");
        }

        // 幂等检查：如果已经是成功状态，直接返回
        if (paymentRecord.getStatus() == 1) {
            log.info("支付回调幂等处理: paymentNo={} 已是成功状态，跳过", paymentNo);
            return;
        }

        if (paymentRecord.getStatus() != 0) {
            throw new BizException(400, "支付记录状态异常，无法回调");
        }

        // 更新支付记录
        paymentRecord.setStatus(1); // 成功
        paymentRecord.setPayTime(LocalDateTime.now());
        paymentRecord.setCallbackData(Map.of(
                "paymentNo", paymentNo,
                "status", "SUCCESS",
                "mockTime", LocalDateTime.now().toString()
        ));
        paymentRecordMapper.updateById(paymentRecord);

        // 更新订单状态
        Order order = orderService.getOrderById(paymentRecord.getOrderId());
        if (order != null && order.getStatus() == OrderService.STATUS_PENDING_PAY) {
            order.setStatus(OrderService.STATUS_PAID);
            order.setPayMethod(paymentRecord.getPaymentMethod());
            order.setPayTime(LocalDateTime.now());
            orderService.updateOrderStatus(order.getId(), OrderService.STATUS_PAID);
        }
    }
}
```

- [ ] **Step 3: 创建 PaymentController.java**

```java
package com.ecommerce.order.controller;

import com.ecommerce.common.result.Result;
import com.ecommerce.order.dto.PaymentRequest;
import com.ecommerce.order.entity.PaymentRecord;
import com.ecommerce.order.service.PaymentService;
import com.ecommerce.security.SecurityUserDetails;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/payment")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    /**
     * 创建支付（获取支付单号）
     */
    @PostMapping
    public Result<PaymentRecord> createPayment(@AuthenticationPrincipal SecurityUserDetails userDetails,
                                               @Valid @RequestBody PaymentRequest request) {
        PaymentRecord record = paymentService.createPayment(
                userDetails.getUserId(), request.getOrderId(), request.getPaymentMethod()
        );
        return Result.success(record);
    }

    /**
     * 模拟支付回调
     * 实际生产环境中，这个接口由支付平台回调调用
     */
    @PostMapping("/mock-callback")
    public Result<Void> mockCallback(@RequestBody Map<String, String> request) {
        String paymentNo = request.get("paymentNo");
        if (paymentNo == null || paymentNo.isEmpty()) {
            return Result.error(400, "paymentNo不能为空");
        }
        paymentService.mockPayCallback(paymentNo);
        return Result.success();
    }
}
```

- [ ] **Step 4: 创建 OrderController.java**

```java
package com.ecommerce.order.controller;

import com.ecommerce.common.result.PageResult;
import com.ecommerce.common.result.Result;
import com.ecommerce.order.dto.CreateOrderRequest;
import com.ecommerce.order.dto.OrderDetailVO;
import com.ecommerce.order.dto.OrderListVO;
import com.ecommerce.order.entity.Order;
import com.ecommerce.order.service.OrderService;
import com.ecommerce.security.SecurityUserDetails;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    /**
     * 创建订单
     */
    @PostMapping
    public Result<Order> createOrder(@AuthenticationPrincipal SecurityUserDetails userDetails,
                                     @Valid @RequestBody CreateOrderRequest request) {
        Order order = orderService.createOrder(userDetails.getUserId(), request);
        return Result.success(order);
    }

    /**
     * 取消订单
     */
    @PutMapping("/{id}/cancel")
    public Result<Void> cancelOrder(@AuthenticationPrincipal SecurityUserDetails userDetails,
                                     @PathVariable Long id) {
        orderService.cancelOrder(userDetails.getUserId(), id);
        return Result.success();
    }

    /**
     * 确认收货（完成订单）
     */
    @PutMapping("/{id}/complete")
    public Result<Void> completeOrder(@AuthenticationPrincipal SecurityUserDetails userDetails,
                                      @PathVariable Long id) {
        orderService.completeOrder(userDetails.getUserId(), id);
        return Result.success();
    }

    /**
     * 订单列表（分页 + 状态筛选）
     */
    @GetMapping
    public Result<PageResult<OrderListVO>> listOrders(@AuthenticationPrincipal SecurityUserDetails userDetails,
                                                     @RequestParam(required = false) Integer status,
                                                     @RequestParam(defaultValue = "1") int page,
                                                     @RequestParam(defaultValue = "10") int size) {
        return Result.success(orderService.listOrders(userDetails.getUserId(), status, page, size));
    }

    /**
     * 订单详情
     */
    @GetMapping("/{id}")
    public Result<OrderDetailVO> getOrderDetail(@AuthenticationPrincipal SecurityUserDetails userDetails,
                                                @PathVariable Long id) {
        return Result.success(orderService.getOrderDetail(userDetails.getUserId(), id));
    }

    /**
     * 管理员发货
     */
    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/admin/{id}/ship")
    public Result<Void> shipOrder(@PathVariable Long id) {
        orderService.shipOrder(id);
        return Result.success();
    }
}
```

- [ ] **Step 5: 验证编译**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn compile -q
```

Expected: 编译成功。

- [ ] **Step 6: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add backend/src/main/java/com/ecommerce/order/
git commit -m "feat: add PaymentService, PaymentController, OrderController with full order flow"
```

---

### Task 7: SecurityConfig 更新 - 开放支付回调接口

**Files:**
- Modify: `backend/src/main/java/com/ecommerce/common/config/SecurityConfig.java`

- [ ] **Step 1: 在 SecurityConfig 中添加支付回调的白名单路径**

在 `SecurityConfig.java` 的 `requestMatchers` 链中，在 `"/api/admin/**"` 之前添加支付回调路径：

```java
.requestMatchers("/api/payment/mock-callback").permitAll()
```

完整替换 `authorizeHttpRequests` 部分：

```java
.authorizeHttpRequests(auth -> auth
        .requestMatchers(
                "/api/auth/**",
                "/doc.html",
                "/v3/api-docs/**",
                "/swagger-ui/**",
                "/swagger-resources/**",
                "/webjars/**"
        ).permitAll()
        .requestMatchers(HttpMethod.GET, "/api/products/**", "/api/categories/**").permitAll()
        .requestMatchers(HttpMethod.GET, "/api/search/**").permitAll()
        .requestMatchers(HttpMethod.GET, "/api/seckill/list").permitAll()
        .requestMatchers("/api/payment/mock-callback").permitAll()
        .requestMatchers("/api/admin/**").hasRole("ADMIN")
        .anyRequest().authenticated()
)
```

- [ ] **Step 2: 验证编译**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn compile -q
```

- [ ] **Step 3: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add backend/src/main/java/com/ecommerce/common/config/SecurityConfig.java
git commit -m "feat: allow mock payment callback endpoint without auth"
```

---

### Task 8: 验收测试

- [ ] **Step 1: 启动应用**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn spring-boot:run &
sleep 15
```

- [ ] **Step 2: 测试完整流程**

```bash
# 设置变量
TOKEN=""  # 替换为实际JWT token

# ========== 购物车测试 ==========

# 1. 添加商品到购物车
curl -s -X POST http://localhost:8080/api/cart \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d '{"productId":1,"skuId":1,"quantity":2}'

# 2. 查询购物车列表
curl -s http://localhost:8080/api/cart \
  -H "Authorization: Bearer $TOKEN"

# 3. 更新购物车项
curl -s -X PUT http://localhost:8080/api/cart/1 \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d '{"quantity":3}'

# 4. 全选
curl -s -X PUT "http://localhost:8080/api/cart/checkAll?checked=1" \
  -H "Authorization: Bearer $TOKEN"

# 5. 删除购物车项
curl -s -X DELETE http://localhost:8080/api/cart \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d '[2]'

# ========== 订单测试 ==========

# 6. 创建订单
curl -s -X POST http://localhost:8080/api/orders \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d '{"cartItemIds":[1],"addressId":1,"remark":"尽快发货"}'

# 7. 查询订单列表
curl -s "http://localhost:8080/api/orders?page=1&size=10" \
  -H "Authorization: Bearer $TOKEN"

# 8. 查询订单详情
curl -s http://localhost:8080/api/orders/1 \
  -H "Authorization: Bearer $TOKEN"

# ========== 支付测试 ==========

# 9. 创建支付
curl -s -X POST http://localhost:8080/api/payment \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d '{"orderId":1,"paymentMethod":"MOCK"}'

# 记录返回的 paymentNo

# 10. 模拟支付回调
curl -s -X POST http://localhost:8080/api/payment/mock-callback \
  -H "Content-Type: application/json" \
  -d '{"paymentNo":"替换为实际paymentNo"}'

# 11. 再次回调（测试幂等）
curl -s -X POST http://localhost:8080/api/payment/mock-callback \
  -H "Content-Type: application/json" \
  -d '{"paymentNo":"替换为实际paymentNo"}'

# 12. 查询订单详情（验证状态已变为已支付）
curl -s http://localhost:8080/api/orders/1 \
  -H "Authorization: Bearer $TOKEN"

# ========== 取消订单测试 ==========

# 13. 创建另一个订单用于取消测试
curl -s -X POST http://localhost:8080/api/orders \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d '{"cartItemIds":[2],"addressId":1}'

# 14. 取消订单
curl -s -X PUT http://localhost:8080/api/orders/2/cancel \
  -H "Authorization: Bearer $TOKEN"

# ========== 确认收货测试 ==========

# 15. 管理员发货（使用ADMIN角色的token）
ADMIN_TOKEN=""  # 替换为ADMIN的JWT token
curl -s -X PUT http://localhost:8080/api/orders/admin/1/ship \
  -H "Authorization: Bearer $ADMIN_TOKEN"

# 16. 用户确认收货
curl -s -X PUT http://localhost:8080/api/orders/1/complete \
  -H "Authorization: Bearer $TOKEN"

# 17. 查询订单列表（按状态筛选：已完成）
curl -s "http://localhost:8080/api/orders?status=4&page=1&size=10" \
  -H "Authorization: Bearer $TOKEN"
```

- [ ] **Step 3: 验收清单**

| # | 功能 | 预期结果 |
|---|------|---------|
| 1 | `POST /api/cart` 添加购物车 | 返回 200，重复添加同SKU时数量累加 |
| 2 | `GET /api/cart` 购物车列表 | 返回带商品名称、SKU名称、价格的列表 |
| 3 | `PUT /api/cart/{id}` 更新数量 | 返回 200 |
| 4 | `DELETE /api/cart` 删除购物车项 | 返回 200 |
| 5 | `PUT /api/cart/checkAll` 全选 | 返回 200 |
| 6 | `POST /api/orders` 创建订单 | 返回订单信息，status=0，购物车项已清除 |
| 7 | `GET /api/orders` 订单列表 | 返回分页列表，含状态文本 |
| 8 | `GET /api/orders/{id}` 订单详情 | 返回含订单项的完整信息 |
| 9 | `POST /api/payment` 创建支付 | 返回支付记录，含 paymentNo |
| 10 | `POST /api/payment/mock-callback` 模拟支付 | 订单状态变为1（已支付） |
| 11 | 支付回调幂等 | 重复回调不报错，状态不变 |
| 12 | `PUT /api/orders/{id}/cancel` 取消订单 | 订单状态变为5，库存恢复 |
| 13 | `PUT /api/orders/admin/{id}/ship` 管理员发货 | 需ADMIN角色，状态变为3 |
| 14 | `PUT /api/orders/{id}/complete` 确认收货 | 状态变为4 |
| 15 | `GET /api/orders?status=4` 状态筛选 | 只返回已完成的订单 |
| 16 | 创建订单库存不足 | 返回 400 错误 |
| 17 | 取消非待支付订单 | 返回 400 错误 |

- [ ] **Step 4: 停止应用**

```bash
# 查找并停止 spring-boot 进程
pkill -f "spring-boot:run" || true
```

- [ ] **Step 5: Final Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add -A
git commit -m "feat: complete Phase 3 - cart and order system"
```

---

## Phase 3 完成标志

- [ ] 四张新表创建成功（cart_item, orders, order_item, payment_record）
- [ ] JSON TypeHandler 正常工作（address_snapshot, callback_data）
- [ ] 购物车 CRUD 正常（添加/更新/删除/全选/列表带商品信息）
- [ ] 订单创建正常（事务保证库存扣减+订单创建原子性）
- [ ] 取消订单正常（库存恢复）
- [ ] 支付模拟正常（创建支付记录 + 回调幂等）
- [ ] 订单状态机正常（待支付 -> 已支付 -> 已发货 -> 已完成）
- [ ] 管理员发货接口正常（ADMIN 角色校验）
- [ ] 订单分页查询 + 状态筛选正常
- [ ] 订单详情含订单项正常
- [ ] Knife4j API 文档可访问，展示所有新接口
- [ ] SecurityConfig 支付回调白名单配置正确

## 下一步

Phase 3 完成后，继续执行 **Phase 4: 后台管理 + 数据仪表盘**（详细计划文件 `2026-06-01-phase4-admin.md`）。
