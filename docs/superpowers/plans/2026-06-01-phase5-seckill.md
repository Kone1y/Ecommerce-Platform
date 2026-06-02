# Phase 5: 秒杀系统 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 实现高并发秒杀系统，包括Redis预扣减库存、Guava RateLimiter本地限流、Redis Lua脚本原子库存扣减+一人一单校验、RabbitMQ异步下单、防重复下单、超时未支付恢复库存。

**Architecture:** 秒杀商品库存预热到Redis。使用Redis Lua脚本实现原子库存扣减+一人一单校验。扣减成功后发MQ消息，消费者异步创建订单。超时未支付恢复库存。Guava RateLimiter做本地限流（单机QPS控制）。秒杀流程：限流 -> Redis Lua原子扣减 -> 发MQ -> 异步创建订单。

**Tech Stack:** Spring Boot 3.2, MyBatis-Plus 3.5.5, Spring Security 6, Redis 7, RabbitMQ 3.13, Guava 33, Knife4j 4.4.0, Lombok, Maven

**Project Root:** `D:\AppCode\langchain\ecommerce-platform`
**Backend Root:** `D:/AppCode/langchain/ecommerce-platform/backend`
**Base Package:** `com.ecommerce`

---

## 文件结构总览

```
ecommerce-platform/
  docker-compose.yml                                   (modify: add RabbitMQ)
  sql/schema.sql                                       (modify: add seckill tables)
  backend/
    pom.xml                                            (modify: add RabbitMQ + Guava deps)
    src/main/resources/
      application.yml                                  (modify: add RabbitMQ config)
      lua/
        seckill.lua                                    (new: Redis Lua script)
    src/main/java/com/ecommerce/
      common/config/
        RabbitMQConfig.java                            (new)
        RedisConfig.java                               (existing, no change)
        SecurityConfig.java                            (modify: add seckill list permit)
      seckill/
        entity/
          SeckillProduct.java                          (new)
          SeckillOrder.java                            (new)
        mapper/
          SeckillProductMapper.java                    (new)
          SeckillOrderMapper.java                      (new)
        dto/
          SeckillProductRequest.java                   (new)
          SeckillOrderDTO.java                         (new)
          SeckillResultVO.java                         (new)
        service/
          SeckillProductService.java                   (new)
          SeckillStockService.java                     (new)
          SeckillService.java                          (new)
        consumer/
          SeckillOrderConsumer.java                    (new)
        controller/
          SeckillAdminController.java                  (new)
          SeckillController.java                        (new)
    src/test/java/com/ecommerce/seckill/
      service/
        SeckillServiceTest.java                        (new)
        SeckillStockServiceTest.java                   (new)
```

---

### Task 1: 数据库扩展 + Docker Compose RabbitMQ + Maven 依赖

**Files:**
- Modify: `ecommerce-platform/sql/schema.sql`
- Modify: `ecommerce-platform/docker-compose.yml`
- Modify: `ecommerce-platform/backend/pom.xml`
- Modify: `ecommerce-platform/backend/src/main/resources/application.yml`
- Create: `ecommerce-platform/backend/src/main/java/com/ecommerce/common/config/RabbitMQConfig.java`

- [ ] **Step 1: 添加秒杀表到 schema.sql**

在 `sql/schema.sql` 文件末尾追加：

```sql
-- 秒杀商品表
CREATE TABLE IF NOT EXISTS `seckill_product` (
    `id` BIGINT PRIMARY KEY AUTO_INCREMENT,
    `product_id` BIGINT NOT NULL COMMENT '关联商品ID',
    `sku_id` BIGINT NOT NULL COMMENT '关联SKU ID',
    `seckill_price` DECIMAL(10,2) NOT NULL COMMENT '秒杀价格',
    `total_stock` INT NOT NULL COMMENT '总库存',
    `available_stock` INT NOT NULL COMMENT '可用库存',
    `start_time` DATETIME NOT NULL COMMENT '秒杀开始时间',
    `end_time` DATETIME NOT NULL COMMENT '秒杀结束时间',
    `status` TINYINT DEFAULT 1 COMMENT '1-进行中 0-未开始 2-已结束',
    `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
    `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX `idx_product_id` (`product_id`),
    INDEX `idx_time` (`start_time`, `end_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='秒杀商品表';

-- 秒杀订单表
CREATE TABLE IF NOT EXISTS `seckill_order` (
    `id` BIGINT PRIMARY KEY AUTO_INCREMENT,
    `user_id` BIGINT NOT NULL COMMENT '用户ID',
    `order_id` BIGINT COMMENT '关联订单ID（异步创建成功后填充）',
    `seckill_product_id` BIGINT NOT NULL COMMENT '秒杀商品ID',
    `status` TINYINT DEFAULT 0 COMMENT '0-排队中 1-成功 2-失败',
    `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY `uk_user_product` (`user_id`, `seckill_product_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='秒杀订单表';
```

- [ ] **Step 2: 添加 RabbitMQ 到 docker-compose.yml**

修改 `docker-compose.yml`，在 `redis` 服务后添加 RabbitMQ 服务：

```yaml
services:
  mysql:
    image: mysql:8.0
    container_name: ecommerce-mysql
    environment:
      MYSQL_ROOT_PASSWORD: root123456
      MYSQL_DATABASE: ecommerce
      MYSQL_CHARACTER_SET_SERVER: utf8mb4
      MYSQL_COLLATION_SERVER: utf8mb4_unicode_ci
    ports:
      - "3306:3306"
    volumes:
      - mysql-data:/var/lib/mysql
      - ./sql/schema.sql:/docker-entrypoint-initdb.d/01-schema.sql
    command: --default-authentication-plugin=mysql_native_password

  redis:
    image: redis:7-alpine
    container_name: ecommerce-redis
    ports:
      - "6379:6379"
    volumes:
      - redis-data:/data

  rabbitmq:
    image: rabbitmq:3.13-management-alpine
    container_name: ecommerce-rabbitmq
    ports:
      - "5672:5672"
      - "15672:15672"
    environment:
      RABBITMQ_DEFAULT_USER: admin
      RABBITMQ_DEFAULT_PASS: admin123456
    volumes:
      - rabbitmq-data:/var/lib/rabbitmq

volumes:
  mysql-data:
  redis-data:
  rabbitmq-data:
```

- [ ] **Step 3: 添加 Maven 依赖到 pom.xml**

在 `pom.xml` 的 `<dependencies>` 节点中，`<!-- Test -->` 注释之前添加 RabbitMQ 和 Guava 依赖：

```xml
        <!-- RabbitMQ -->
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-amqp</artifactId>
        </dependency>

        <!-- Guava (RateLimiter) -->
        <dependency>
            <groupId>com.google.guava</groupId>
            <artifactId>guava</artifactId>
            <version>33.2.0-jre</version>
        </dependency>
```

- [ ] **Step 4: 添加 RabbitMQ 配置到 application.yml**

在 `application.yml` 中 `spring.data.redis` 配置之后添加 RabbitMQ 配置：

```yaml
  rabbitmq:
    host: localhost
    port: 5672
    username: admin
    password: admin123456
    virtual-host: /
    listener:
      simple:
        acknowledge-mode: manual
        prefetch: 10
        retry:
          enabled: true
          max-attempts: 3
          initial-interval: 1000
```

- [ ] **Step 5: 创建 RabbitMQConfig.java**

Create `ecommerce-platform/backend/src/main/java/com/ecommerce/common/config/RabbitMQConfig.java`:

```java
package com.ecommerce.common.config;

import org.springframework.amqp.core.*;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    /**
     * 秒杀订单交换机 - Topic类型
     */
    public static final String SECKILL_EXCHANGE = "seckill.order.exchange";

    /**
     * 秒杀下单队列
     */
    public static final String SECKILL_ORDER_QUEUE = "seckill.order.queue";

    /**
     * 秒杀下单路由键
     */
    public static final String SECKILL_ORDER_ROUTING_KEY = "seckill.order.create";

    /**
     * 秒杀死信队列（超时未支付/处理失败的消息）
     */
    public static final String SECKILL_DLQ_EXCHANGE = "seckill.dlx.exchange";
    public static final String SECKILL_DLQ_QUEUE = "seckill.dlx.queue";
    public static final String SECKILL_DLQ_ROUTING_KEY = "seckill.dlx.reject";

    @Bean
    public MessageConverter jsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    @Bean
    public TopicExchange seckillExchange() {
        return new TopicExchange(SECKILL_EXCHANGE, true, false);
    }

    @Bean
    public Queue seckillOrderQueue() {
        return QueueBuilder.durable(SECKILL_ORDER_QUEUE)
                .withArgument("x-dead-letter-exchange", SECKILL_DLQ_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", SECKILL_DLQ_ROUTING_KEY)
                .build();
    }

    @Bean
    public Binding seckillOrderBinding() {
        return BindingBuilder.bind(seckillOrderQueue())
                .to(seckillExchange())
                .with(SECKILL_ORDER_ROUTING_KEY);
    }

    @Bean
    public TopicExchange seckillDlxExchange() {
        return new TopicExchange(SECKILL_DLQ_EXCHANGE, true, false);
    }

    @Bean
    public Queue seckillDlxQueue() {
        return QueueBuilder.durable(SECKILL_DLQ_QUEUE).build();
    }

    @Bean
    public Binding seckillDlqBinding() {
        return BindingBuilder.bind(seckillDlxQueue())
                .to(seckillDlxExchange())
                .with(SECKILL_DLQ_ROUTING_KEY);
    }
}
```

- [ ] **Step 6: 启动 RabbitMQ 容器**

```bash
cd D:/AppCode/langchain/ecommerce-platform
docker-compose up -d rabbitmq
```

等待 20 秒后验证：

```bash
docker exec ecommerce-rabbitmq rabbitmqctl list_users
```

Expected: 显示 admin 用户。

- [ ] **Step 7: 同步数据库表**

```bash
docker exec -i ecommerce-mysql mysql -uroot -proot123456 ecommerce < D:/AppCode/langchain/ecommerce-platform/sql/schema.sql
```

```bash
docker exec ecommerce-mysql mysql -uroot -proot123456 -e "USE ecommerce; SHOW TABLES;"
```

Expected: 输出包含 `seckill_product` 和 `seckill_order`。

- [ ] **Step 8: 验证编译**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn compile -q
```

Expected: 编译成功。

- [ ] **Step 9: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add docker-compose.yml sql/schema.sql backend/pom.xml backend/src/main/resources/application.yml backend/src/main/java/com/ecommerce/common/config/RabbitMQConfig.java
git commit -m "feat(phase5): add seckill DB tables, RabbitMQ infrastructure, and MQ config"
```

---

### Task 2: 秒杀商品管理 - Entity/Mapper/Service/Controller

**Files:**
- Create: `ecommerce-platform/backend/src/main/java/com/ecommerce/seckill/entity/SeckillProduct.java`
- Create: `ecommerce-platform/backend/src/main/java/com/ecommerce/seckill/entity/SeckillOrder.java`
- Create: `ecommerce-platform/backend/src/main/java/com/ecommerce/seckill/mapper/SeckillProductMapper.java`
- Create: `ecommerce-platform/backend/src/main/java/com/ecommerce/seckill/mapper/SeckillOrderMapper.java`
- Create: `ecommerce-platform/backend/src/main/java/com/ecommerce/seckill/dto/SeckillProductRequest.java`
- Create: `ecommerce-platform/backend/src/main/java/com/ecommerce/seckill/service/SeckillProductService.java`
- Create: `ecommerce-platform/backend/src/main/java/com/ecommerce/seckill/controller/SeckillAdminController.java`

- [ ] **Step 1: 创建 SeckillProduct.java**

```java
package com.ecommerce.seckill.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("seckill_product")
public class SeckillProduct {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 关联商品ID */
    private Long productId;

    /** 关联SKU ID */
    private Long skuId;

    /** 秒杀价格 */
    private BigDecimal seckillPrice;

    /** 总库存 */
    private Integer totalStock;

    /** 可用库存 */
    private Integer availableStock;

    /** 秒杀开始时间 */
    private LocalDateTime startTime;

    /** 秒杀结束时间 */
    private LocalDateTime endTime;

    /** 状态: 1-进行中 0-未开始 2-已结束 */
    private Integer status;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
```

- [ ] **Step 2: 创建 SeckillOrder.java**

```java
package com.ecommerce.seckill.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("seckill_order")
public class SeckillOrder {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 用户ID */
    private Long userId;

    /** 关联订单ID（异步创建成功后填充） */
    private Long orderId;

    /** 秒杀商品ID */
    private Long seckillProductId;

    /** 状态: 0-排队中 1-成功 2-失败 */
    private Integer status;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
```

- [ ] **Step 3: 创建 SeckillProductMapper.java**

```java
package com.ecommerce.seckill.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ecommerce.seckill.entity.SeckillProduct;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface SeckillProductMapper extends BaseMapper<SeckillProduct> {
}
```

- [ ] **Step 4: 创建 SeckillOrderMapper.java**

```java
package com.ecommerce.seckill.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ecommerce.seckill.entity.SeckillOrder;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface SeckillOrderMapper extends BaseMapper<SeckillOrder> {
}
```

- [ ] **Step 5: 创建 SeckillProductRequest.java**

```java
package com.ecommerce.seckill.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class SeckillProductRequest {

    @NotNull(message = "商品ID不能为空")
    private Long productId;

    @NotNull(message = "SKU ID不能为空")
    private Long skuId;

    @NotNull(message = "秒杀价格不能为空")
    @Positive(message = "秒杀价格必须大于0")
    private java.math.BigDecimal seckillPrice;

    @NotNull(message = "总库存不能为空")
    @Positive(message = "总库存必须大于0")
    private Integer totalStock;

    @NotNull(message = "开始时间不能为空")
    private LocalDateTime startTime;

    @NotNull(message = "结束时间不能为空")
    private LocalDateTime endTime;
}
```

- [ ] **Step 6: 创建 SeckillProductService.java**

```java
package com.ecommerce.seckill.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ecommerce.common.exception.BizException;
import com.ecommerce.seckill.dto.SeckillProductRequest;
import com.ecommerce.seckill.entity.SeckillProduct;
import com.ecommerce.seckill.mapper.SeckillProductMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class SeckillProductService {

    private final SeckillProductMapper seckillProductMapper;

    /**
     * Admin: 创建秒杀商品
     */
    @Transactional
    public SeckillProduct createSeckillProduct(SeckillProductRequest request) {
        // 校验时间
        if (request.getEndTime().isBefore(request.getStartTime())) {
            throw new BizException(400, "结束时间不能早于开始时间");
        }

        SeckillProduct product = new SeckillProduct();
        product.setProductId(request.getProductId());
        product.setSkuId(request.getSkuId());
        product.setSeckillPrice(request.getSeckillPrice());
        product.setTotalStock(request.getTotalStock());
        product.setAvailableStock(request.getTotalStock());
        product.setStartTime(request.getStartTime());
        product.setEndTime(request.getEndTime());
        product.setStatus(0); // 初始为未开始

        seckillProductMapper.insert(product);

        log.info("创建秒杀商品: id={}, productId={}, stock={}", product.getId(), product.getProductId(), product.getTotalStock());
        return product;
    }

    /**
     * Admin: 更新秒杀商品
     */
    @Transactional
    public void updateSeckillProduct(Long id, SeckillProductRequest request) {
        SeckillProduct product = getById(id);

        if (product.getStatus() == 1) {
            throw new BizException(400, "进行中的秒杀商品不能修改");
        }

        if (request.getEndTime().isBefore(request.getStartTime())) {
            throw new BizException(400, "结束时间不能早于开始时间");
        }

        product.setProductId(request.getProductId());
        product.setSkuId(request.getSkuId());
        product.setSeckillPrice(request.getSeckillPrice());
        product.setTotalStock(request.getTotalStock());
        product.setAvailableStock(request.getTotalStock());
        product.setStartTime(request.getStartTime());
        product.setEndTime(request.getEndTime());

        seckillProductMapper.updateById(product);
        log.info("更新秒杀商品: id={}", id);
    }

    /**
     * Admin: 删除秒杀商品
     */
    public void deleteSeckillProduct(Long id) {
        SeckillProduct product = getById(id);
        if (product.getStatus() == 1) {
            throw new BizException(400, "进行中的秒杀商品不能删除");
        }
        seckillProductMapper.deleteById(id);
        log.info("删除秒杀商品: id={}", id);
    }

    /**
     * Admin: 分页查询秒杀商品
     */
    public Page<SeckillProduct> pageList(int pageNum, int pageSize) {
        return seckillProductMapper.selectPage(
                new Page<>(pageNum, pageSize),
                new LambdaQueryWrapper<SeckillProduct>()
                        .orderByDesc(SeckillProduct::getCreateTime)
        );
    }

    /**
     * Public: 获取进行中的秒杀商品列表
     */
    public List<SeckillProduct> listActive() {
        return seckillProductMapper.selectList(
                new LambdaQueryWrapper<SeckillProduct>()
                        .eq(SeckillProduct::getStatus, 1)
                        .le(SeckillProduct::getStartTime, LocalDateTime.now())
                        .ge(SeckillProduct::getEndTime, LocalDateTime.now())
                        .orderByAsc(SeckillProduct::getStartTime)
        );
    }

    /**
     * 获取所有未结束的秒杀商品（用于库存预热）
     */
    public List<SeckillProduct> listNotEnded() {
        return seckillProductMapper.selectList(
                new LambdaQueryWrapper<SeckillProduct>()
                        .ne(SeckillProduct::getStatus, 2)
        );
    }

    /**
     * 更新秒杀商品状态
     */
    public void updateStatus(Long id, int status) {
        seckillProductMapper.update(null,
                new LambdaUpdateWrapper<SeckillProduct>()
                        .eq(SeckillProduct::getId, id)
                        .set(SeckillProduct::getStatus, status)
        );
    }

    /**
     * 减少可用库存
     */
    public void decrementAvailableStock(Long seckillProductId) {
        seckillProductMapper.update(null,
                new LambdaUpdateWrapper<SeckillProduct>()
                        .eq(SeckillProduct::getId, seckillProductId)
                        .gt(SeckillProduct::getAvailableStock, 0)
                        .setSql("available_stock = available_stock - 1")
        );
    }

    /**
     * 恢复可用库存
     */
    public void incrementAvailableStock(Long seckillProductId) {
        seckillProductMapper.update(null,
                new LambdaUpdateWrapper<SeckillProduct>()
                        .eq(SeckillProduct::getId, seckillProductId)
                        .setSql("available_stock = available_stock + 1")
        );
    }

    public SeckillProduct getById(Long id) {
        SeckillProduct product = seckillProductMapper.selectById(id);
        if (product == null) {
            throw new BizException(404, "秒杀商品不存在");
        }
        return product;
    }
}
```

- [ ] **Step 7: 创建 SeckillAdminController.java**

```java
package com.ecommerce.seckill.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ecommerce.common.result.Result;
import com.ecommerce.seckill.dto.SeckillProductRequest;
import com.ecommerce.seckill.entity.SeckillProduct;
import com.ecommerce.seckill.service.SeckillProductService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/seckill")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class SeckillAdminController {

    private final SeckillProductService seckillProductService;

    @PostMapping
    public Result<SeckillProduct> create(@Valid @RequestBody SeckillProductRequest request) {
        return Result.success(seckillProductService.createSeckillProduct(request));
    }

    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody SeckillProductRequest request) {
        seckillProductService.updateSeckillProduct(id, request);
        return Result.success();
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        seckillProductService.deleteSeckillProduct(id);
        return Result.success();
    }

    @GetMapping
    public Result<Page<SeckillProduct>> page(
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "10") int pageSize) {
        return Result.success(seckillProductService.pageList(pageNum, pageSize));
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
git add backend/src/main/java/com/ecommerce/seckill/entity/ backend/src/main/java/com/ecommerce/seckill/mapper/ backend/src/main/java/com/ecommerce/seckill/dto/SeckillProductRequest.java backend/src/main/java/com/ecommerce/seckill/service/SeckillProductService.java backend/src/main/java/com/ecommerce/seckill/controller/SeckillAdminController.java
git commit -m "feat(phase5): add seckill product entity, mapper, service, and admin controller"
```

---

### Task 3: Redis 库存预热

**Files:**
- Create: `ecommerce-platform/backend/src/main/java/com/ecommerce/seckill/service/SeckillStockService.java`

- [ ] **Step 1: 创建 SeckillStockService.java**

```java
package com.ecommerce.seckill.service;

import com.ecommerce.seckill.entity.SeckillProduct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class SeckillStockService {

    private final RedisTemplate<String, Object> redisTemplate;
    private final StringRedisTemplate stringRedisTemplate;

    /**
     * Redis Key 前缀
     */
    private static final String STOCK_KEY_PREFIX = "seckill:stock:";
    private static final String ORDERED_KEY_PREFIX = "seckill:ordered:";

    /**
     * 预热单个秒杀商品库存到Redis
     *
     * @param seckillProductId 秒杀商品ID
     * @param stock            可用库存
     * @param expireSeconds    过期时间（秒）
     */
    public void preloadStock(Long seckillProductId, int stock, long expireSeconds) {
        String stockKey = STOCK_KEY_PREFIX + seckillProductId;
        redisTemplate.opsForValue().set(stockKey, stock, expireSeconds, TimeUnit.SECONDS);
        log.info("预热秒杀库存: seckillProductId={}, stock={}, expireSeconds={}", seckillProductId, stock, expireSeconds);
    }

    /**
     * 批量预热所有未结束的秒杀商品库存
     */
    public void preloadAllStock(List<SeckillProduct> products) {
        for (SeckillProduct product : products) {
            if (product.getAvailableStock() > 0) {
                long expireSeconds = java.time.Duration.between(
                        java.time.LocalDateTime.now(),
                        product.getEndTime()
                ).getSeconds() + 3600; // 多加1小时缓冲

                if (expireSeconds > 0) {
                    preloadStock(product.getId(), product.getAvailableStock(), expireSeconds);
                }
            }
        }
        log.info("批量预热秒杀库存完成, 共{}个商品", products.size());
    }

    /**
     * 获取Redis中的剩余库存
     */
    public Integer getStock(Long seckillProductId) {
        String stockKey = STOCK_KEY_PREFIX + seckillProductId;
        Object stock = redisTemplate.opsForValue().get(stockKey);
        return stock != null ? (Integer) stock : 0;
    }

    /**
     * 恢复Redis库存（+1）
     */
    public void restoreStock(Long seckillProductId) {
        String stockKey = STOCK_KEY_PREFIX + seckillProductId;
        redisTemplate.opsForValue().increment(stockKey);
        log.info("恢复秒杀库存: seckillProductId={}", seckillProductId);
    }

    /**
     * 扣减Redis库存（-1），返回扣减后的值
     */
    public Long decrementStock(Long seckillProductId) {
        String stockKey = STOCK_KEY_PREFIX + seckillProductId;
        return redisTemplate.opsForValue().increment(stockKey, -1);
    }

    /**
     * 标记用户已下单（一人一单）
     */
    public boolean markUserOrdered(Long userId, Long seckillProductId) {
        String orderedKey = ORDERED_KEY_PREFIX + userId + ":" + seckillProductId;
        Boolean result = stringRedisTemplate.opsForValue().setIfAbsent(orderedKey, "1", 24, TimeUnit.HOURS);
        return Boolean.TRUE.equals(result);
    }

    /**
     * 检查用户是否已下单
     */
    public boolean hasUserOrdered(Long userId, Long seckillProductId) {
        String orderedKey = ORDERED_KEY_PREFIX + userId + ":" + seckillProductId;
        return Boolean.TRUE.equals(stringRedisTemplate.hasKey(orderedKey));
    }

    /**
     * 删除用户下单标记
     */
    public void removeUserOrdered(Long userId, Long seckillProductId) {
        String orderedKey = ORDERED_KEY_PREFIX + userId + ":" + seckillProductId;
        stringRedisTemplate.delete(orderedKey);
    }

    /**
     * 删除库存Key
     */
    public void removeStock(Long seckillProductId) {
        String stockKey = STOCK_KEY_PREFIX + seckillProductId;
        redisTemplate.delete(stockKey);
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
git add backend/src/main/java/com/ecommerce/seckill/service/SeckillStockService.java
git commit -m "feat(phase5): add Redis stock preloading service for seckill"
```

---

### Task 4: 秒杀核心 - Redis Lua脚本 + 限流 + MQ发送

**Files:**
- Create: `ecommerce-platform/backend/src/main/resources/lua/seckill.lua`
- Create: `ecommerce-platform/backend/src/main/java/com/ecommerce/seckill/dto/SeckillOrderDTO.java`
- Create: `ecommerce-platform/backend/src/main/java/com/ecommerce/seckill/service/SeckillService.java`

- [ ] **Step 1: 创建 Redis Lua 脚本 seckill.lua**

Create `ecommerce-platform/backend/src/main/resources/lua/seckill.lua`:

```lua
-- 秒杀库存扣减 Lua 脚本
-- 参数: KEYS[1] = 库存Key, KEYS[2] = 用户已下单Key, ARGV[1] = userId
-- 返回: 0-成功, 1-库存不足, 2-重复下单

local stockKey = KEYS[1]
local orderedKey = KEYS[2]
local userId = ARGV[1]

-- 1. 检查用户是否已下单（一人一单）
local isOrdered = redis.call('GET', orderedKey)
if isOrdered then
    return 2  -- 重复下单
end

-- 2. 获取当前库存
local stock = tonumber(redis.call('GET', stockKey))
if not stock or stock <= 0 then
    return 1  -- 库存不足
end

-- 3. 扣减库存（原子操作）
redis.call('DECRBY', stockKey, 1)

-- 4. 标记用户已下单
redis.call('SET', orderedKey, '1', 'EX', 86400)  -- 24小时过期

return 0  -- 成功
```

- [ ] **Step 2: 创建 SeckillOrderDTO.java（MQ消息体）**

```java
package com.ecommerce.seckill.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 秒杀订单MQ消息体
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SeckillOrderDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 用户ID */
    private Long userId;

    /** 秒杀商品ID */
    private Long seckillProductId;

    /** SKU ID */
    private Long skuId;

    /** 消息发送时间 */
    private LocalDateTime sendTime;

    /** 消息唯一ID（幂等校验用） */
    private String messageId;
}
```

- [ ] **Step 3: 创建 SeckillService.java（核心秒杀逻辑）**

```java
package com.ecommerce.seckill.service;

import com.ecommerce.common.exception.BizException;
import com.ecommerce.common.config.RabbitMQConfig;
import com.ecommerce.seckill.dto.SeckillOrderDTO;
import com.ecommerce.seckill.entity.SeckillProduct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.scripting.support.ResourceScriptSource;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class SeckillService {

    private final StringRedisTemplate stringRedisTemplate;
    private final RabbitTemplate rabbitTemplate;
    private final SeckillProductService seckillProductService;

    /** Redis Key 前缀 */
    private static final String STOCK_KEY_PREFIX = "seckill:stock:";
    private static final String ORDERED_KEY_PREFIX = "seckill:ordered:";

    /** Lua脚本返回码 */
    private static final long LUA_SUCCESS = 0L;
    private static final long LUA_STOCK_EMPTY = 1L;
    private static final long LUA_DUPLICATE_ORDER = 2L;

    /** 每个秒杀商品的本地限流器 ( permits per second ) */
    private final Map<Long, com.google.common.util.concurrent.RateLimiter> rateLimiters = new ConcurrentHashMap<>();

    /** 默认限流：每秒500个请求 */
    private static final double DEFAULT_PERMITS_PER_SECOND = 500.0;

    private DefaultRedisScript<Long> seckillScript;

    /**
     * 初始化 Lua 脚本
     */
    @PostConstruct
    public void init() {
        seckillScript = new DefaultRedisScript<>();
        seckillScript.setResultType(Long.class);
        seckillScript.setScriptSource(new ResourceScriptSource(new ClassPathResource("lua/seckill.lua")));
        log.info("秒杀Lua脚本加载完成");
    }

    /**
     * 执行秒杀
     *
     * @param userId            用户ID
     * @param seckillProductId  秒杀商品ID
     * @return 秒杀结果消息
     */
    public String doSeckill(Long userId, Long seckillProductId) {
        // 1. 查询秒杀商品
        SeckillProduct seckillProduct = seckillProductService.getById(seckillProductId);

        // 2. 校验秒杀时间
        LocalDateTime now = LocalDateTime.now();
        if (now.isBefore(seckillProduct.getStartTime())) {
            throw new BizException(400, "秒杀尚未开始");
        }
        if (now.isAfter(seckillProduct.getEndTime())) {
            throw new BizException(400, "秒杀已结束");
        }

        // 3. 校验状态
        if (seckillProduct.getStatus() != 1) {
            throw new BizException(400, "秒杀活动未在进行中");
        }

        // 4. 本地限流（Guava RateLimiter）
        com.google.common.util.concurrent.RateLimiter rateLimiter = rateLimiters.computeIfAbsent(
                seckillProductId, k -> com.google.common.util.concurrent.RateLimiter.create(DEFAULT_PERMITS_PER_SECOND)
        );
        if (!rateLimiter.tryAcquire()) {
            throw new BizException(429, "服务器繁忙，请稍后再试");
        }

        // 5. 执行 Redis Lua 脚本：原子库存扣减 + 一人一单校验
        String stockKey = STOCK_KEY_PREFIX + seckillProductId;
        String orderedKey = ORDERED_KEY_PREFIX + userId + ":" + seckillProductId;

        Long result = stringRedisTemplate.execute(
                seckillScript,
                java.util.List.of(stockKey, orderedKey),
                userId.toString()
        );

        if (result == null) {
            log.error("秒杀Lua脚本执行返回null: userId={}, seckillProductId={}", userId, seckillProductId);
            throw new BizException(500, "系统异常，请稍后再试");
        }

        // 6. 处理Lua脚本返回结果
        switch (result.intValue()) {
            case (int) LUA_SUCCESS:
                // 扣减成功，发送MQ消息
                sendSeckillOrderMessage(userId, seckillProductId, seckillProduct.getSkuId());
                log.info("秒杀成功: userId={}, seckillProductId={}", userId, seckillProductId);
                return "排队中，正在处理订单...";

            case (int) LUA_STOCK_EMPTY:
                throw new BizException(400, "商品已被抢光");

            case (int) LUA_DUPLICATE_ORDER:
                throw new BizException(400, "您已经参与过此次秒杀");

            default:
                log.error("秒杀Lua脚本未知返回值: result={}, userId={}, seckillProductId={}", result, userId, seckillProductId);
                throw new BizException(500, "系统异常，请稍后再试");
        }
    }

    /**
     * 发送秒杀订单MQ消息
     */
    private void sendSeckillOrderMessage(Long userId, Long seckillProductId, Long skuId) {
        SeckillOrderDTO dto = new SeckillOrderDTO();
        dto.setUserId(userId);
        dto.setSeckillProductId(seckillProductId);
        dto.setSkuId(skuId);
        dto.setSendTime(LocalDateTime.now());
        dto.setMessageId(UUID.randomUUID().toString());

        rabbitTemplate.convertAndSend(
                RabbitMQConfig.SECKILL_EXCHANGE,
                RabbitMQConfig.SECKILL_ORDER_ROUTING_KEY,
                dto
        );
        log.info("发送秒杀订单MQ消息: messageId={}, userId={}, seckillProductId={}",
                dto.getMessageId(), userId, seckillProductId);
    }

    /**
     * 预热库存并更新限流器
     */
    public void preloadSeckillProduct(SeckillProduct product) {
        long expireSeconds = java.time.Duration.between(
                LocalDateTime.now(),
                product.getEndTime()
        ).getSeconds() + 3600;

        // 预热Redis库存
        String stockKey = STOCK_KEY_PREFIX + product.getId();
        stringRedisTemplate.opsForValue().set(
                stockKey,
                product.getAvailableStock().toString(),
                expireSeconds,
                TimeUnit.SECONDS
        );

        // 初始化限流器
        rateLimiters.put(product.getId(),
                com.google.common.util.concurrent.RateLimiter.create(DEFAULT_PERMITS_PER_SECOND));

        log.info("预热秒杀商品: id={}, stock={}, expireSeconds={}",
                product.getId(), product.getAvailableStock(), expireSeconds);
    }

    /**
     * 更新限流器配置（动态调整QPS）
     */
    public void updateRateLimiter(Long seckillProductId, double permitsPerSecond) {
        com.google.common.util.concurrent.RateLimiter oldLimiter = rateLimiters.get(seckillProductId);
        if (oldLimiter != null) {
            rateLimiters.put(seckillProductId,
                    com.google.common.util.concurrent.RateLimiter.create(permitsPerSecond));
        }
        log.info("更新限流器: seckillProductId={}, permitsPerSecond={}", seckillProductId, permitsPerSecond);
    }
}
```

- [ ] **Step 4: 确保 lua 目录存在并验证文件**

```bash
ls D:/AppCode/langchain/ecommerce-platform/backend/src/main/resources/lua/seckill.lua
```

Expected: 文件存在。

- [ ] **Step 5: 验证编译**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn compile -q
```

Expected: 编译成功。

- [ ] **Step 6: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add backend/src/main/resources/lua/seckill.lua backend/src/main/java/com/ecommerce/seckill/dto/SeckillOrderDTO.java backend/src/main/java/com/ecommerce/seckill/service/SeckillService.java
git commit -m "feat(phase5): add Redis Lua atomic stock deduction, RateLimiter, and MQ message sending"
```

---

### Task 5: MQ 异步下单 - SeckillOrderConsumer

**Files:**
- Create: `ecommerce-platform/backend/src/main/java/com/ecommerce/seckill/consumer/SeckillOrderConsumer.java`
- Create: `ecommerce-platform/backend/src/main/java/com/ecommerce/seckill/dto/SeckillResultVO.java`

- [ ] **Step 1: 创建 SeckillResultVO.java**

```java
package com.ecommerce.seckill.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SeckillResultVO {

    /** 秒杀订单ID */
    private Long seckillOrderId;

    /** 关联订单ID（创建成功后有值） */
    private Long orderId;

    /** 状态: 0-排队中 1-成功 2-失败 */
    private Integer status;

    /** 状态描述 */
    private String statusDesc;

    public static SeckillResultVO pending(Long seckillOrderId) {
        SeckillResultVO vo = new SeckillResultVO();
        vo.setSeckillOrderId(seckillOrderId);
        vo.setStatus(0);
        vo.setStatusDesc("排队中");
        return vo;
    }

    public static SeckillResultVO success(Long seckillOrderId, Long orderId) {
        SeckillResultVO vo = new SeckillResultVO();
        vo.setSeckillOrderId(seckillOrderId);
        vo.setOrderId(orderId);
        vo.setStatus(1);
        vo.setStatusDesc("下单成功");
        return vo;
    }

    public static SeckillResultVO failed(Long seckillOrderId) {
        SeckillResultVO vo = new SeckillResultVO();
        vo.setSeckillOrderId(seckillOrderId);
        vo.setStatus(2);
        vo.setStatusDesc("下单失败");
        return vo;
    }
}
```

- [ ] **Step 2: 创建 SeckillOrderConsumer.java**

```java
package com.ecommerce.seckill.consumer;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ecommerce.common.config.RabbitMQConfig;
import com.ecommerce.seckill.dto.SeckillOrderDTO;
import com.ecommerce.seckill.entity.SeckillOrder;
import com.ecommerce.seckill.entity.SeckillProduct;
import com.ecommerce.seckill.mapper.SeckillOrderMapper;
import com.ecommerce.seckill.service.SeckillProductService;
import com.ecommerce.seckill.service.SeckillStockService;
import com.ecommerce.order.service.OrderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.concurrent.TimeUnit;

@Slf4j
@Component
@RequiredArgsConstructor
public class SeckillOrderConsumer {

    private final SeckillOrderMapper seckillOrderMapper;
    private final SeckillProductService seckillProductService;
    private final SeckillStockService seckillStockService;
    private final OrderService orderService;

    /**
     * 消费秒杀订单消息，异步创建订单
     * 幂等处理：通过 messageId 去重
     */
    @RabbitListener(queues = RabbitMQConfig.SECKILL_ORDER_QUEUE)
    public void onSeckillOrderMessage(SeckillOrderDTO dto,
                                       @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag,
                                       com.rabbitmq.channel.Channel channel) {
        log.info("收到秒杀订单消息: messageId={}, userId={}, seckillProductId={}",
                dto.getMessageId(), dto.getUserId(), dto.getSeckillProductId());

        try {
            // 1. 幂等性校验：检查是否已存在相同的秒杀订单记录
            SeckillOrder existingOrder = seckillOrderMapper.selectOne(
                    new LambdaQueryWrapper<SeckillOrder>()
                            .eq(SeckillOrder::getUserId, dto.getUserId())
                            .eq(SeckillOrder::getSeckillProductId, dto.getSeckillProductId())
            );

            if (existingOrder != null && existingOrder.getStatus() == 1) {
                log.info("秒杀订单已处理（幂等）: userId={}, seckillProductId={}, orderId={}",
                        dto.getUserId(), dto.getSeckillProductId(), existingOrder.getOrderId());
                channel.basicAck(deliveryTag, false);
                return;
            }

            // 2. 创建秒杀订单记录（状态=0 排队中）
            if (existingOrder == null) {
                SeckillOrder seckillOrder = new SeckillOrder();
                seckillOrder.setUserId(dto.getUserId());
                seckillOrder.setSeckillProductId(dto.getSeckillProductId());
                seckillOrder.setStatus(0); // 排队中
                seckillOrderMapper.insert(seckillOrder);
            }

            // 3. 调用 OrderService 创建实际订单
            Long orderId = orderService.createSeckillOrder(
                    dto.getUserId(),
                    dto.getSeckillProductId(),
                    dto.getSkuId()
            );

            // 4. 更新秒杀订单状态为成功
            seckillOrderMapper.update(null,
                    new LambdaQueryWrapper<SeckillOrder>()  // 使用select + updateById避免条件匹配问题
            );
            // 使用正确的更新方式
            SeckillOrder updateOrder = seckillOrderMapper.selectOne(
                    new LambdaQueryWrapper<SeckillOrder>()
                            .eq(SeckillOrder::getUserId, dto.getUserId())
                            .eq(SeckillOrder::getSeckillProductId, dto.getSeckillProductId())
            );
            if (updateOrder != null) {
                updateOrder.setStatus(1); // 成功
                updateOrder.setOrderId(orderId);
                seckillOrderMapper.updateById(updateOrder);
            }

            log.info("秒杀订单创建成功: messageId={}, orderId={}, userId={}, seckillProductId={}",
                    dto.getMessageId(), orderId, dto.getUserId(), dto.getSeckillProductId());

            // 5. 确认消息
            channel.basicAck(deliveryTag, false);

        } catch (Exception e) {
            log.error("秒杀订单处理失败: messageId={}, userId={}, seckillProductId={}",
                    dto.getMessageId(), dto.getUserId(), dto.getSeckillProductId(), e);

            // 更新秒杀订单状态为失败
            try {
                SeckillOrder failedOrder = seckillOrderMapper.selectOne(
                        new LambdaQueryWrapper<SeckillOrder>()
                                .eq(SeckillOrder::getUserId, dto.getUserId())
                                .eq(SeckillOrder::getSeckillProductId, dto.getSeckillProductId())
                );
                if (failedOrder != null && failedOrder.getStatus() == 0) {
                    failedOrder.setStatus(2); // 失败
                    seckillOrderMapper.updateById(failedOrder);
                }

                // 恢复 Redis 库存
                seckillStockService.restoreStock(dto.getSeckillProductId());
                // 恢复 MySQL 库存
                seckillProductService.incrementAvailableStock(dto.getSeckillProductId());
                log.info("已恢复库存: seckillProductId={}", dto.getSeckillProductId());

                // 恢复用户已下单标记
                seckillStockService.removeUserOrdered(dto.getUserId(), dto.getSeckillProductId());
            } catch (Exception ex) {
                log.error("恢复库存失败: seckillProductId={}", dto.getSeckillProductId(), ex);
            }

            // 拒绝消息，不重新入队（避免无限重试）
            try {
                channel.basicNack(deliveryTag, false, false);
            } catch (Exception ex) {
                log.error("消息拒绝失败", ex);
            }
        }
    }
}
```

**注意:** 上面 Consumer 中的 OrderService.createSeckillOrder() 方法需要在 Phase 3 的 OrderService 中添加。如果 Phase 3 尚未实现此方法，Task 6 中会提供完整的实现代码。

- [ ] **Step 3: 在 OrderService 中添加 createSeckillOrder 方法**

如果 Phase 3 的 OrderService 中没有 `createSeckillOrder` 方法，需要在 `OrderService` 中添加：

```java
/**
 * 秒杀下单专用：创建订单
 * 由 MQ Consumer 异步调用
 *
 * @param userId            用户ID
 * @param seckillProductId  秒杀商品ID
 * @param skuId             SKU ID
 * @return 订单ID
 */
@Transactional
public Long createSeckillOrder(Long userId, Long seckillProductId, Long skuId) {
    // 1. 查询秒杀商品信息
    SeckillProduct seckillProduct = seckillProductService.getById(seckillProductId);

    // 2. 查询SKU信息获取商品详情
    ProductSku sku = productSkuMapper.selectById(skuId);
    if (sku == null) {
        throw new BizException(404, "SKU不存在");
    }

    Product product = productMapper.selectById(seckillProduct.getProductId());
    if (product == null) {
        throw new BizException(404, "商品不存在");
    }

    // 3. 查询用户默认收货地址
    UserAddress address = addressService.getDefaultAddress(userId);
    if (address == null) {
        throw new BizException(400, "请先设置收货地址");
    }

    // 4. 创建订单
    Order order = new Order();
    order.setOrderNo(generateOrderNo());
    order.setUserId(userId);
    order.setTotalAmount(seckillProduct.getSeckillPrice());
    order.setPayAmount(seckillProduct.getSeckillPrice());
    order.setFreightAmount(BigDecimal.ZERO);
    order.setStatus(0); // 待支付
    order.setAddressSnapshot(buildAddressSnapshot(address));

    orderMapper.insert(order);

    // 5. 创建订单项
    OrderItem orderItem = new OrderItem();
    orderItem.setOrderId(order.getId());
    orderItem.setProductId(product.getId());
    orderItem.setSkuId(skuId);
    orderItem.setProductName(product.getName());
    orderItem.setSkuName(sku.getSkuName());
    orderItem.setProductImage(product.getMainImage());
    orderItem.setPrice(seckillProduct.getSeckillPrice());
    orderItem.setQuantity(1);
    orderItem.setTotalPrice(seckillProduct.getSeckillPrice());

    orderItemMapper.insert(orderItem);

    // 6. 扣减 SKU 库存
    productSkuMapper.update(null,
            new LambdaUpdateWrapper<ProductSku>()
                    .eq(ProductSku::getId, skuId)
                    .gt(ProductSku::getStock, 0)
                    .setSql("stock = stock - 1")
    );

    // 7. 扣减 MySQL 秒杀商品可用库存
    seckillProductService.decrementAvailableStock(seckillProductId);

    log.info("秒杀订单创建成功: orderId={}, userId={}, seckillProductId={}, skuId={}",
            order.getId(), userId, seckillProductId, skuId);

    return order.getId();
}
```

**注意:** 此方法需要注入 `SeckillProductService`、`ProductSkuMapper`、`ProductMapper`、`AddressService` 等依赖。如果这些依赖在 Phase 3 的 OrderService 中尚不存在，需要在 Phase 5 执行时补充注入。

- [ ] **Step 4: 验证编译**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn compile -q
```

Expected: 编译成功（可能需要先补充 OrderService 中的 createSeckillOrder 方法）。

- [ ] **Step 5: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add backend/src/main/java/com/ecommerce/seckill/consumer/SeckillOrderConsumer.java backend/src/main/java/com/ecommerce/seckill/dto/SeckillResultVO.java
git commit -m "feat(phase5): add MQ consumer for async seckill order creation with idempotency and stock restore"
```

---

### Task 6: 秒杀查询接口 - SeckillController

**Files:**
- Create: `ecommerce-platform/backend/src/main/java/com/ecommerce/seckill/controller/SeckillController.java`

- [ ] **Step 1: 创建 SeckillController.java**

```java
package com.ecommerce.seckill.controller;

import com.ecommerce.common.result.Result;
import com.ecommerce.security.SecurityUserDetails;
import com.ecommerce.seckill.dto.SeckillResultVO;
import com.ecommerce.seckill.entity.SeckillOrder;
import com.ecommerce.seckill.entity.SeckillProduct;
import com.ecommerce.seckill.mapper.SeckillOrderMapper;
import com.ecommerce.seckill.service.SeckillProductService;
import com.ecommerce.seckill.service.SeckillService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/seckill")
@RequiredArgsConstructor
@Tag(name = "秒杀接口", description = "秒杀商品查询、秒杀下单、秒杀结果查询")
public class SeckillController {

    private final SeckillService seckillService;
    private final SeckillProductService seckillProductService;
    private final SeckillOrderMapper seckillOrderMapper;

    /**
     * 获取进行中的秒杀商品列表（公开接口，无需登录）
     */
    @GetMapping("/list")
    @Operation(summary = "获取秒杀商品列表")
    public Result<List<Map<String, Object>>> listActiveSeckillProducts() {
        List<SeckillProduct> products = seckillProductService.listActive();

        List<Map<String, Object>> result = products.stream().map(p -> {
            Map<String, Object> map = new HashMap<>();
            map.put("id", p.getId());
            map.put("productId", p.getProductId());
            map.put("skuId", p.getSkuId());
            map.put("seckillPrice", p.getSeckillPrice());
            map.put("totalStock", p.getTotalStock());
            map.put("availableStock", p.getAvailableStock());
            map.put("startTime", p.getStartTime());
            map.put("endTime", p.getEndTime());
            map.put("status", p.getStatus());
            return map;
        }).collect(Collectors.toList());

        return Result.success(result);
    }

    /**
     * 执行秒杀
     */
    @PostMapping("/{seckillProductId}")
    @Operation(summary = "执行秒杀")
    public Result<String> doSeckill(
            @AuthenticationPrincipal SecurityUserDetails userDetails,
            @PathVariable Long seckillProductId) {
        String message = seckillService.doSeckill(userDetails.getUserId(), seckillProductId);
        return Result.success(message);
    }

    /**
     * 查询秒杀结果
     */
    @GetMapping("/result/{seckillProductId}")
    @Operation(summary = "查询秒杀结果")
    public Result<SeckillResultVO> getSeckillResult(
            @AuthenticationPrincipal SecurityUserDetails userDetails,
            @PathVariable Long seckillProductId) {
        Long userId = userDetails.getUserId();

        SeckillOrder seckillOrder = seckillOrderMapper.selectOne(
                new LambdaQueryWrapper<SeckillOrder>()
                        .eq(SeckillOrder::getUserId, userId)
                        .eq(SeckillOrder::getSeckillProductId, seckillProductId)
        );

        if (seckillOrder == null) {
            return Result.success(null);
        }

        SeckillResultVO vo;
        switch (seckillOrder.getStatus()) {
            case 0:
                vo = SeckillResultVO.pending(seckillOrder.getId());
                break;
            case 1:
                vo = SeckillResultVO.success(seckillOrder.getId(), seckillOrder.getOrderId());
                break;
            case 2:
                vo = SeckillResultVO.failed(seckillOrder.getId());
                break;
            default:
                vo = SeckillResultVO.failed(seckillOrder.getId());
        }

        return Result.success(vo);
    }
}
```

- [ ] **Step 2: 验证 SecurityConfig 包含秒杀公开接口**

确认 `SecurityConfig.java` 中已有以下配置（在 Phase 1 中已添加）：

```java
.requestMatchers(HttpMethod.GET, "/api/seckill/list").permitAll()
```

这行确保秒杀商品列表不需要登录即可访问。如果不存在，需添加到 `SecurityConfig` 的 `authorizeHttpRequests` 链中。

- [ ] **Step 3: 验证编译**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn compile -q
```

Expected: 编译成功。

- [ ] **Step 4: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add backend/src/main/java/com/ecommerce/seckill/controller/SeckillController.java
git commit -m "feat(phase5): add public seckill list API, seckill execution API, and result query API"
```

---

### Task 7: 验收测试

**Files:**
- Create: `ecommerce-platform/backend/src/test/java/com/ecommerce/seckill/service/SeckillServiceTest.java`
- Create: `ecommerce-platform/backend/src/test/java/com/ecommerce/seckill/service/SeckillStockServiceTest.java`

- [ ] **Step 1: 创建 SeckillStockServiceTest.java**

```java
package com.ecommerce.seckill.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class SeckillStockServiceTest {

    @Autowired
    private SeckillStockService seckillStockService;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    private static final Long TEST_SECKILL_PRODUCT_ID = 99999L;
    private static final Long TEST_USER_ID = 88888L;

    @AfterEach
    void cleanup() {
        stringRedisTemplate.delete("seckill:stock:" + TEST_SECKILL_PRODUCT_ID);
        stringRedisTemplate.delete("seckill:ordered:" + TEST_USER_ID + ":" + TEST_SECKILL_PRODUCT_ID);
    }

    @Test
    void testPreloadAndDecrementStock() {
        // 预热库存
        seckillStockService.preloadStock(TEST_SECKILL_PRODUCT_ID, 100, 3600);

        // 查询库存
        Integer stock = seckillStockService.getStock(TEST_SECKILL_PRODUCT_ID);
        assertEquals(100, stock);

        // 扣减库存
        Long remaining = seckillStockService.decrementStock(TEST_SECKILL_PRODUCT_ID);
        assertEquals(99L, remaining);

        // 再次查询
        stock = seckillStockService.getStock(TEST_SECKILL_PRODUCT_ID);
        assertEquals(99, stock);
    }

    @Test
    void testRestoreStock() {
        seckillStockService.preloadStock(TEST_SECKILL_PRODUCT_ID, 50, 3600);
        seckillStockService.decrementStock(TEST_SECKILL_PRODUCT_ID);

        seckillStockService.restoreStock(TEST_SECKILL_PRODUCT_ID);

        Integer stock = seckillStockService.getStock(TEST_SECKILL_PRODUCT_ID);
        assertEquals(50, stock);
    }

    @Test
    void testMarkUserOrdered() {
        boolean firstMark = seckillStockService.markUserOrdered(TEST_USER_ID, TEST_SECKILL_PRODUCT_ID);
        assertTrue(firstMark, "首次标记应返回 true");

        boolean secondMark = seckillStockService.markUserOrdered(TEST_USER_ID, TEST_SECKILL_PRODUCT_ID);
        assertFalse(secondMark, "重复标记应返回 false");

        assertTrue(seckillStockService.hasUserOrdered(TEST_USER_ID, TEST_SECKILL_PRODUCT_ID));

        seckillStockService.removeUserOrdered(TEST_USER_ID, TEST_SECKILL_PRODUCT_ID);
        assertFalse(seckillStockService.hasUserOrdered(TEST_USER_ID, TEST_SECKILL_PRODUCT_ID));
    }
}
```

- [ ] **Step 2: 创建 SeckillServiceTest.java**

```java
package com.ecommerce.seckill.service;

import com.ecommerce.common.exception.BizException;
import com.ecommerce.seckill.entity.SeckillProduct;
import com.ecommerce.seckill.mapper.SeckillOrderMapper;
import com.ecommerce.seckill.mapper.SeckillProductMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class SeckillServiceTest {

    @Autowired
    private SeckillService seckillService;

    @Autowired
    private SeckillStockService seckillStockService;

    @Autowired
    private SeckillProductMapper seckillProductMapper;

    @Autowired
    private SeckillOrderMapper seckillOrderMapper;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    private Long seckillProductId;
    private static final Long TEST_USER_1 = 100001L;
    private static final Long TEST_USER_2 = 100002L;

    @BeforeEach
    void setup() {
        // 创建测试秒杀商品
        SeckillProduct product = new SeckillProduct();
        product.setProductId(1L);
        product.setSkuId(1L);
        product.setSeckillPrice(new BigDecimal("9.90"));
        product.setTotalStock(10);
        product.setAvailableStock(10);
        product.setStartTime(LocalDateTime.now().minusMinutes(10));
        product.setEndTime(LocalDateTime.now().plusHours(1));
        product.setStatus(1);
        seckillProductMapper.insert(product);
        seckillProductId = product.getId();

        // 预热库存
        seckillService.preloadSeckillProduct(product);
    }

    @AfterEach
    void cleanup() {
        // 清理Redis
        stringRedisTemplate.delete("seckill:stock:" + seckillProductId);
        stringRedisTemplate.delete("seckill:ordered:" + TEST_USER_1 + ":" + seckillProductId);
        stringRedisTemplate.delete("seckill:ordered:" + TEST_USER_2 + ":" + seckillProductId);

        // 清理DB
        if (seckillProductId != null) {
            seckillProductMapper.deleteById(seckillProductId);
            seckillOrderMapper.delete(
                    new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<com.ecommerce.seckill.entity.SeckillOrder>()
                            .eq(com.ecommerce.seckill.entity.SeckillOrder::getSeckillProductId, seckillProductId)
            );
        }
    }

    @Test
    void testDoSeckillSuccess() {
        // 第一次秒杀应成功
        String result = seckillService.doSeckill(TEST_USER_1, seckillProductId);
        assertNotNull(result);
        assertTrue(result.contains("排队中"));

        // 检查Redis库存已扣减
        Integer stock = seckillStockService.getStock(seckillProductId);
        assertEquals(9, stock);

        // 检查用户已标记
        assertTrue(seckillStockService.hasUserOrdered(TEST_USER_1, seckillProductId));
    }

    @Test
    void testDoSeckillDuplicateOrder() {
        seckillService.doSeckill(TEST_USER_1, seckillProductId);

        BizException ex = assertThrows(BizException.class,
                () -> seckillService.doSeckill(TEST_USER_1, seckillProductId));
        assertEquals(400, ex.getCode());
        assertTrue(ex.getMessage().contains("已经参与"));
    }

    @Test
    void testDoSeckillStockEmpty() {
        // 消耗所有库存
        seckillService.doSeckill(TEST_USER_1, seckillProductId);
        // 直接在Redis中把库存设为0
        stringRedisTemplate.opsForValue().set("seckill:stock:" + seckillProductId, "0");

        BizException ex = assertThrows(BizException.class,
                () -> seckillService.doSeckill(TEST_USER_2, seckillProductId));
        assertEquals(400, ex.getCode());
        assertTrue(ex.getMessage().contains("抢光"));
    }

    @Test
    void testDoSeckillNotStarted() {
        // 修改商品状态为未开始
        SeckillProduct product = seckillProductMapper.selectById(seckillProductId);
        product.setStartTime(LocalDateTime.now().plusHours(1));
        product.setEndTime(LocalDateTime.now().plusHours(2));
        seckillProductMapper.updateById(product);

        BizException ex = assertThrows(BizException.class,
                () -> seckillService.doSeckill(TEST_USER_1, seckillProductId));
        assertEquals(400, ex.getCode());
        assertTrue(ex.getMessage().contains("尚未开始"));
    }
}
```

- [ ] **Step 3: 运行 SeckillStockServiceTest**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn test -Dtest=SeckillStockServiceTest -q
```

Expected: 全部测试通过。

- [ ] **Step 4: 运行 SeckillServiceTest**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn test -Dtest=SeckillServiceTest -q
```

Expected: 全部测试通过（注意：MQ消费者测试可能需要 RabbitMQ 运行）。

- [ ] **Step 5: 端到端手动验收**

启动应用后执行以下验收步骤：

```bash
# 1. 确保所有服务运行
docker-compose up -d
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn spring-boot:run &
sleep 20

# 2. 登录获取Token
TOKEN=$(curl -s -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"admin123"}' | grep -o '"accessToken":"[^"]*"' | cut -d'"' -f4)
echo "Token: $TOKEN"

# 3. Admin: 创建秒杀商品
curl -s -X POST http://localhost:8080/api/admin/seckill \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "productId": 1,
    "skuId": 1,
    "seckillPrice": 9.90,
    "totalStock": 100,
    "startTime": "2026-06-01T10:00:00",
    "endTime": "2026-06-01T12:00:00"
  }'

# 4. 获取秒杀商品列表（公开接口）
curl -s http://localhost:8080/api/seckill/list

# 5. 执行秒杀（用户）
curl -s -X POST http://localhost:8080/api/seckill/1 \
  -H "Authorization: Bearer $TOKEN"

# 6. 查询秒杀结果
curl -s http://localhost:8080/api/seckill/result/1 \
  -H "Authorization: Bearer $TOKEN"

# 7. 重复秒杀（应返回"已参与"）
curl -s -X POST http://localhost:8080/api/seckill/1 \
  -H "Authorization: Bearer $TOKEN"
```

验收清单：

- [ ] Admin 创建秒杀商品成功
- [ ] 秒杀商品列表可公开访问
- [ ] 用户执行秒杀返回"排队中"
- [ ] 重复秒杀返回"已参与"
- [ ] 库存不足返回"已抢光"
- [ ] 查询秒杀结果返回正确状态
- [ ] RabbitMQ 管理界面可访问 `http://localhost:15672`（admin/admin123456）
- [ ] Knife4j 文档 `http://localhost:8080/doc.html` 展示秒杀相关接口

- [ ] **Step 6: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add backend/src/test/java/com/ecommerce/seckill/
git commit -m "test(phase5): add seckill stock service and seckill service unit tests"
```

---

## Phase 5 完成标志

- [ ] Docker Compose 包含 MySQL + Redis + RabbitMQ 且全部启动成功
- [ ] RabbitMQ 管理界面可访问 `http://localhost:15672`
- [ ] Admin 可创建/更新/删除秒杀商品
- [ ] 秒杀商品库存成功预热到 Redis
- [ ] Redis Lua 脚本原子扣减库存 + 一人一单校验正常
- [ ] Guava RateLimiter 本地限流生效
- [ ] 扣减成功后 MQ 消息正确发送和消费
- [ ] MQ Consumer 异步创建订单并更新秒杀订单状态
- [ ] 订单失败时 Redis 和 MySQL 库存正确恢复
- [ ] 幂等处理：重复消息不会创建重复订单
- [ ] 公开秒杀列表接口无需登录可访问
- [ ] 秒杀结果查询接口返回正确状态
- [ ] 所有单元测试通过
- [ ] Knife4j 文档展示完整秒杀接口

## 下一步

Phase 5 完成后，继续执行 **Phase 6: 搜索服务（Elasticsearch）**（详细计划文件 `2026-06-01-phase6-search.md`）。
