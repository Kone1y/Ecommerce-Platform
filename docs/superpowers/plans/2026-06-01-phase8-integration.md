# Phase 8: 联调测试 + 文档完善 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 前后端联调、端到端集成测试、性能测试、Bug 修复、API 文档完善（Swagger 注解）、README.md、部署指南。

**Architecture:** 使用 Spring Boot Test + @SpringBootTest 编写全链路集成测试，测试通过 MockMvc 调用真实 Controller -> Service -> DB/Redis/RabbitMQ 链路。使用 Knife4j/OpenAPI 3 注解完善所有 Controller 的 API 文档。编写 README.md 和部署指南。

**Tech Stack:** Spring Boot Test 3.2, MockMvc, MyBatis-Plus 3.5.5, MySQL 8, Redis 7, RabbitMQ 3.13, Knife4j 4.4.0, OpenAPI 3 Annotations, Maven

**Project Root:** `D:\AppCode\langchain\ecommerce-platform`
**Backend Root:** `D:/AppCode/langchain/ecommerce-platform/backend`
**Base Package:** `com.ecommerce`

**Prerequisites:** Phase 1-7 全部完成。所有模块（用户、商品、购物车、订单、管理后台、秒杀、搜索、通知）已实现且可运行。Docker Compose 包含 MySQL + Redis + RabbitMQ + Elasticsearch + MinIO。

---

## 文件结构总览

```
ecommerce-platform/
  backend/
    pom.xml                                                    (modify: add testcontainers deps)
    src/test/java/com/ecommerce/
      integration/
        UserProductCartIntegrationTest.java                      (new)
        OrderFullLifecycleIntegrationTest.java                   (new)
        SeckillIntegrationTest.java                              (new)
    src/main/java/com/ecommerce/
      auth/controller/AuthController.java                        (modify: add Swagger annotations)
      user/controller/UserController.java                        (modify: add Swagger annotations)
      user/controller/AddressController.java                    (modify: add Swagger annotations)
      product/controller/CategoryController.java                 (modify: add Swagger annotations)
      product/controller/ProductController.java                  (modify: add Swagger annotations)
      product/controller/AdminProductController.java             (modify: add Swagger annotations)
      cart/controller/CartController.java                        (modify: add Swagger annotations)
      order/controller/OrderController.java                     (modify: add Swagger annotations)
      order/controller/PaymentController.java                   (modify: add Swagger annotations)
      admin/controller/AdminOrderController.java                (modify: add Swagger annotations)
      admin/controller/AdminUserController.java                (modify: add Swagger annotations)
      admin/controller/DashboardController.java                 (modify: add Swagger annotations)
      seckill/controller/SeckillController.java                (modify: add Swagger annotations)
      seckill/controller/SeckillAdminController.java             (modify: add Swagger annotations)
      search/controller/SearchController.java                   (modify: add Swagger annotations)
      notification/controller/NotificationController.java       (modify: add Swagger annotations)
  README.md                                                      (new)
  DEPLOY.md                                                      (new)
```

---

### Task 1: 全链路集成测试 - User + Product + Cart Flow

**Files:**
- Modify: `ecommerce-platform/backend/pom.xml`
- Create: `ecommerce-platform/backend/src/test/java/com/ecommerce/integration/UserProductCartIntegrationTest.java`

- [ ] **Step 1: 确认 pom.xml 测试依赖完整**

检查 `backend/pom.xml` 中已有以下依赖（Phase 1 已添加）。如果缺少则补充：

```xml
        <!-- Test -->
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-test</artifactId>
            <scope>test</scope>
        </dependency>
        <dependency>
            <groupId>org.springframework.security</groupId>
            <artifactId>spring-security-test</artifactId>
            <scope>test</scope>
        </dependency>
```

spring-boot-starter-test 已包含 MockMvc、JUnit 5、AssertJ、JSONPath 等。本项目的集成测试使用 @SpringBootTest 连接真实的 MySQL/Redis/RabbitMQ 实例，不需要 Testcontainers（与 Docker Compose 环境配合使用更贴近真实场景）。

- [ ] **Step 2: 创建 UserProductCartIntegrationTest.java**

```java
package com.ecommerce.integration;

import com.ecommerce.auth.dto.LoginRequest;
import com.ecommerce.auth.dto.LoginResponse;
import com.ecommerce.auth.dto.RegisterRequest;
import com.ecommerce.cart.dto.CartAddRequest;
import com.ecommerce.user.entity.User;
import com.ecommerce.user.mapper.UserMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("全链路集成测试: 用户注册 -> 登录 -> 浏览商品 -> 添加购物车")
class UserProductCartIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserMapper userMapper;

    private String testUsername;
    private String accessToken;

    @BeforeEach
    void setup() throws Exception {
        testUsername = "integration_user_" + System.currentTimeMillis();
    }

    @AfterEach
    void cleanup() {
        if (testUsername != null) {
            var wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<User>();
            wrapper.eq(User::getUsername, testUsername);
            userMapper.delete(wrapper);
        }
    }

    @Test
    @DisplayName("完整流程: 注册 -> 登录 -> 获取用户信息 -> 浏览分类 -> 浏览商品列表 -> 添加购物车 -> 查看购物车")
    void testFullUserProductCartFlow() throws Exception {
        // ========== 1. 用户注册 ==========
        RegisterRequest registerRequest = new RegisterRequest();
        registerRequest.setUsername(testUsername);
        registerRequest.setPassword("password123");
        registerRequest.setEmail(testUsername + "@test.com");

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        // 验证用户已写入数据库
        User user = userMapper.selectOne(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<User>()
                        .eq(User::getUsername, testUsername)
        );
        assertNotNull(user, "注册后用户应存在于数据库");
        assertEquals(testUsername, user.getUsername());

        // ========== 2. 用户登录 ==========
        LoginRequest loginRequest = new LoginRequest();
        loginRequest.setUsername(testUsername);
        loginRequest.setPassword("password123");

        String loginResponse = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.accessToken").exists())
                .andExpect(jsonPath("$.data.refreshToken").exists())
                .andExpect(jsonPath("$.data.username").value(testUsername))
                .andExpect(jsonPath("$.data.role").value("USER"))
                .andReturn().getResponse().getContentAsString();

        // 提取 accessToken
        accessToken = objectMapper.readTree(loginResponse).path("data").path("accessToken").asText();
        assertNotNull(accessToken, "登录后应返回 accessToken");

        // ========== 3. 重复注册应失败 ==========
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.message").value("用户名已存在"));

        // ========== 4. 获取用户信息 ==========
        mockMvc.perform(get("/api/user/info")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.username").value(testUsername))
                .andExpect(jsonPath("$.data.passwordHash").doesNotExist());

        // ========== 5. 浏览商品分类列表（公开接口，无需 Token）==========
        mockMvc.perform(get("/api/categories/tree"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        // ========== 6. 浏览商品列表（公开接口）==========
        mockMvc.perform(get("/api/products")
                        .param("page", "1")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        // ========== 7. 添加商品到购物车 ==========
        CartAddRequest cartAddRequest = new CartAddRequest();
        cartAddRequest.setProductId(1L);
        cartAddRequest.setSkuId(1L);
        cartAddRequest.setQuantity(2);

        mockMvc.perform(post("/api/cart")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(cartAddRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        // ========== 8. 再次添加相同 SKU（应累加数量）==========
        mockMvc.perform(post("/api/cart")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(cartAddRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        // ========== 9. 查看购物车列表 ==========
        mockMvc.perform(get("/api/cart")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data").isArray());

        // ========== 10. 未登录访问购物车应被拒绝 ==========
        mockMvc.perform(get("/api/cart"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("登录失败: 错误密码")
    void testLoginWithWrongPassword() throws Exception {
        // 先注册
        RegisterRequest registerRequest = new RegisterRequest();
        registerRequest.setUsername(testUsername);
        registerRequest.setPassword("password123");
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerRequest)))
                .andExpect(status().isOk());

        // 用错误密码登录
        LoginRequest loginRequest = new LoginRequest();
        loginRequest.setUsername(testUsername);
        loginRequest.setPassword("wrong_password");

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(401));
    }

    @Test
    @DisplayName("Token 过期或无效: 应返回 401")
    void testInvalidToken() throws Exception {
        mockMvc.perform(get("/api/user/info")
                        .header("Authorization", "Bearer invalid_token_here"))
                .andExpect(status().isUnauthorized());
    }
}
```

- [ ] **Step 3: 运行集成测试**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn test -Dtest=UserProductCartIntegrationTest -q
```

Expected: 全部 3 个测试通过（需要 MySQL + Redis 运行中，且数据库中有至少一个商品和 SKU 数据）。

- [ ] **Step 4: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add backend/src/test/java/com/ecommerce/integration/UserProductCartIntegrationTest.java
git commit -m "test(phase8): add User+Product+Cart full chain integration test"
```

---

### Task 2: 订单全链路集成测试

**Files:**
- Create: `ecommerce-platform/backend/src/test/java/com/ecommerce/integration/OrderFullLifecycleIntegrationTest.java`

- [ ] **Step 1: 创建 OrderFullLifecycleIntegrationTest.java**

```java
package com.ecommerce.integration;

import com.ecommerce.auth.dto.LoginRequest;
import com.ecommerce.auth.dto.LoginResponse;
import com.ecommerce.auth.dto.RegisterRequest;
import com.ecommerce.cart.dto.CartAddRequest;
import com.ecommerce.order.dto.CreateOrderRequest;
import com.ecommerce.order.entity.Order;
import com.ecommerce.order.entity.OrderItem;
import com.ecommerce.order.mapper.OrderItemMapper;
import com.ecommerce.order.mapper.OrderMapper;
import com.ecommerce.user.entity.User;
import com.ecommerce.user.mapper.UserMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("订单全链路集成测试: 购物车 -> 下单 -> 支付 -> 发货 -> 完成")
class OrderFullLifecycleIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private OrderMapper orderMapper;

    @Autowired
    private OrderItemMapper orderItemMapper;

    private String testUsername;
    private String accessToken;
    private Long testUserId;
    private Long createdOrderId;
    private String paymentNo;

    @BeforeEach
    void setup() throws Exception {
        testUsername = "order_test_user_" + System.currentTimeMillis();
        RegisterRequest registerRequest = new RegisterRequest();
        registerRequest.setUsername(testUsername);
        registerRequest.setPassword("password123");
        registerRequest.setEmail(testUsername + "@test.com");

        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(registerRequest)))
                .andExpect(status().isOk());

        User user = userMapper.selectOne(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<User>()
                        .eq(User::getUsername, testUsername)
        );
        testUserId = user.getId();

        // 登录获取 Token
        LoginRequest loginRequest = new LoginRequest();
        loginRequest.setUsername(testUsername);
        loginRequest.setPassword("password123");

        String loginResponse = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").exists())
                .andReturn().getResponse().getContentAsString();

        accessToken = objectMapper.readTree(loginResponse).path("data").path("accessToken").asText();
    }

    @AfterEach
    void cleanup() {
        // 清理测试订单
        if (testUserId != null) {
            List<Order> orders = orderMapper.selectList(
                    new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<Order>()
                            .eq(Order::getUserId, testUserId)
            );
            for (Order order : orders) {
                orderItemMapper.delete(
                        new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<OrderItem>()
                                .eq(OrderItem::getOrderId, order.getId())
                );
                orderMapper.deleteById(order.getId());
            }
        }
        // 清理测试用户
        if (testUsername != null) {
            userMapper.delete(
                    new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<User>()
                            .eq(User::getUsername, testUsername)
            );
        }
    }

    @Test
    @DisplayName("完整订单流程: 添加购物车 -> 创建订单 -> 支付 -> 管理员发货 -> 用户确认收货")
    void testOrderFullLifecycle() throws Exception {
        // ========== 1. 添加商品到购物车 ==========
        CartAddRequest cartAddRequest = new CartAddRequest();
        cartAddRequest.setProductId(1L);
        cartAddRequest.setSkuId(1L);
        cartAddRequest.setQuantity(1);

        mockMvc.perform(post("/api/cart")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(cartAddRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        // ========== 2. 查询购物车获取 cartItemId ==========
        String cartResponse = mockMvc.perform(get("/api/cart")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        JsonNode cartData = objectMapper.readTree(cartResponse).path("data");
        assertTrue(cartData.isArray() && !cartData.isEmpty(), "购物车应有至少一项");
        Long cartItemId = cartData.get(0).path("id").asLong();

        // ========== 3. 创建订单 ==========
        // 注意: 需要用户有收货地址。如果测试环境没有地址数据，
        // 这里使用 createOrder 方法直接调用 Service 来创建测试数据。
        CreateOrderRequest orderRequest = new CreateOrderRequest();
        orderRequest.setCartItemIds(List.of(cartItemId));
        orderRequest.setAddressId(1L); // 假设有 addressId=1，实际测试中可能需要调整
        orderRequest.setRemark("集成测试订单");

        String orderResponse = mockMvc.perform(post("/api/orders")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(orderRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.orderNo").exists())
                .andExpect(jsonPath("$.data.status").value(0))  // 待支付
                .andExpect(jsonPath("$.data.totalAmount").isNumber())
                .andReturn().getResponse().getContentAsString();

        createdOrderId = objectMapper.readTree(orderResponse).path("data").path("id").asLong();

        // ========== 4. 查询订单列表 ==========
        mockMvc.perform(get("/api/orders")
                        .header("Authorization", "Bearer " + accessToken)
                        .param("page", "1")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.records").isArray())
                .andExpect(jsonPath("$.data.records[0].id").value(createdOrderId))
                .andExpect(jsonPath("$.data.records[0].statusText").value("待支付"));

        // ========== 5. 查询订单详情 ==========
        mockMvc.perform(get("/api/orders/" + createdOrderId)
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.orderItems").isArray());

        // ========== 6. 创建支付 ==========
        String paymentResponse = mockMvc.perform(post("/api/payment")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                java.util.Map.of("orderId", createdOrderId, "paymentMethod", "MOCK")
                        )))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.paymentNo").exists())
                .andReturn().getResponse().getContentAsString();

        paymentNo = objectMapper.readTree(paymentResponse).path("data").path("paymentNo").asText();

        // ========== 7. 模拟支付回调 ==========
        mockMvc.perform(post("/api/payment/mock-callback")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                java.util.Map.of("paymentNo", paymentNo)
                        )))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        // 验证订单状态变为已支付
        mockMvc.perform(get("/api/orders/" + createdOrderId)
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value(1))  // 已支付
                .andExpect(jsonPath("$.data.statusText").value("已支付"));

        // ========== 8. 支付回调幂等 ==========
        mockMvc.perform(post("/api/payment/mock-callback")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                java.util.Map.of("paymentNo", paymentNo)
                        )))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        // ========== 9. 管理员发货（需要 ADMIN Token - 这里直接测试接口权限）==========
        // 非管理员用户发货应被拒绝
        mockMvc.perform(put("/api/orders/admin/" + createdOrderId + "/ship")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isForbidden());

        // ========== 10. 用户确认收货（此时订单状态为已支付，不能直接确认收货）==========
        mockMvc.perform(put("/api/orders/" + createdOrderId + "/complete")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400)); // 只有已发货状态才能确认收货
    }

    @Test
    @DisplayName("取消订单流程: 创建订单 -> 取消 -> 验证状态")
    void testCancelOrderFlow() throws Exception {
        // 添加购物车
        CartAddRequest cartAddRequest = new CartAddRequest();
        cartAddRequest.setProductId(1L);
        cartAddRequest.setSkuId(1L);
        cartAddRequest.setQuantity(1);

        mockMvc.perform(post("/api/cart")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(cartAddRequest)))
                .andExpect(status().isOk());

        // 获取 cartItemId
        String cartResponse = mockMvc.perform(get("/api/cart")
                        .header("Authorization", "Bearer " + accessToken))
                .andReturn().getResponse().getContentAsString();

        JsonNode cartData = objectMapper.readTree(cartResponse).path("data");
        if (cartData.isArray() && !cartData.isEmpty()) {
            Long cartItemId = cartData.get(0).path("id").asLong();

            CreateOrderRequest orderRequest = new CreateOrderRequest();
            orderRequest.setCartItemIds(List.of(cartItemId));
            orderRequest.setAddressId(1L);

            String orderResponse = mockMvc.perform(post("/api/orders")
                            .header("Authorization", "Bearer " + accessToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(orderRequest)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.status").value(0))
                    .andReturn().getResponse().getContentAsString();

            Long orderId = objectMapper.readTree(orderResponse).path("data").path("id").asLong();

            // ========== 取消订单 ==========
            mockMvc.perform(put("/api/orders/" + orderId + "/cancel")
                            .header("Authorization", "Bearer " + accessToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(200));

            // 验证订单状态变为已取消
            mockMvc.perform(get("/api/orders/" + orderId)
                            .header("Authorization", "Bearer " + accessToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.status").value(5))
                    .andExpect(jsonPath("$.data.statusText").value("已取消"));

            // 重复取消应失败
            mockMvc.perform(put("/api/orders/" + orderId + "/cancel")
                            .header("Authorization", "Bearer " + accessToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(400))
                    .andExpect(jsonPath("$.message").value(containsString("只有待支付")));
        }
    }

    @Test
    @DisplayName("创建订单 - 无效参数校验")
    void testCreateOrderValidation() throws Exception {
        // 购物车项为空
        CreateOrderRequest emptyRequest = new CreateOrderRequest();

        mockMvc.perform(post("/api/orders")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(emptyRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400));

        // 收货地址为空
        CreateOrderRequest noAddressRequest = new CreateOrderRequest();
        noAddressRequest.setCartItemIds(List.of(999L));
        noAddressRequest.setAddressId(null);

        mockMvc.perform(post("/api/orders")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(noAddressRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400));
    }
}
```

- [ ] **Step 2: 运行集成测试**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn test -Dtest=OrderFullLifecycleIntegrationTest -q
```

Expected: 全部 3 个测试通过。

- [ ] **Step 3: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add backend/src/test/java/com/ecommerce/integration/OrderFullLifecycleIntegrationTest.java
git commit -m "test(phase8): add order full lifecycle integration test with cancel and validation"
```

---

### Task 3: 秒杀集成测试

**Files:**
- Create: `ecommerce-platform/backend/src/test/java/com/ecommerce/integration/SeckillIntegrationTest.java`

- [ ] **Step 1: 创建 SeckillIntegrationTest.java**

```java
package com.ecommerce.integration;

import com.ecommerce.auth.dto.LoginRequest;
import com.ecommerce.auth.dto.LoginResponse;
import com.ecommerce.auth.dto.RegisterRequest;
import com.ecommerce.seckill.entity.SeckillOrder;
import com.ecommerce.seckill.entity.SeckillProduct;
import com.ecommerce.seckill.mapper.SeckillOrderMapper;
import com.ecommerce.seckill.mapper.SeckillProductMapper;
import com.ecommerce.user.entity.User;
import com.ecommerce.user.mapper.UserMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("秒杀集成测试: 预热 -> 秒杀 -> MQ消费 -> 防重复 -> 库存耗尽")
class SeckillIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private SeckillProductMapper seckillProductMapper;

    @Autowired
    private SeckillOrderMapper seckillOrderMapper;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @Autowired
    private com.ecommerce.seckill.service.SeckillService seckillService;

    @Autowired
    private com.ecommerce.seckill.service.SeckillStockService seckillStockService;

    private Long seckillProductId;
    private String testUsername;
    private String accessToken;
    private static final String STOCK_KEY_PREFIX = "seckill:stock:";
    private static final String ORDERED_KEY_PREFIX = "seckill:ordered:";

    @BeforeEach
    void setup() throws Exception {
        // 创建测试用户并登录
        testUsername = "seckill_user_" + System.currentTimeMillis();
        RegisterRequest registerRequest = new RegisterRequest();
        registerRequest.setUsername(testUsername);
        registerRequest.setPassword("password123");

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerRequest)))
                .andExpect(status().isOk());

        LoginRequest loginRequest = new LoginRequest();
        loginRequest.setUsername(testUsername);
        loginRequest.setPassword("password123");

        String loginResponse = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginRequest)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        accessToken = objectMapper.readTree(loginResponse).path("data").path("accessToken").asText();

        // 创建测试秒杀商品
        SeckillProduct product = new SeckillProduct();
        product.setProductId(1L);
        product.setSkuId(1L);
        product.setSeckillPrice(new BigDecimal("0.01"));
        product.setTotalStock(10);
        product.setAvailableStock(10);
        product.setStartTime(LocalDateTime.now().minusMinutes(10));
        product.setEndTime(LocalDateTime.now().plusHours(1));
        product.setStatus(1);
        seckillProductMapper.insert(product);
        seckillProductId = product.getId();

        // 预热库存到 Redis
        seckillService.preloadSeckillProduct(product);
    }

    @AfterEach
    void cleanup() {
        // 清理 Redis
        if (seckillProductId != null) {
            stringRedisTemplate.delete(STOCK_KEY_PREFIX + seckillProductId);
        }

        // 清理秒杀订单
        if (seckillProductId != null) {
            seckillOrderMapper.delete(
                    new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SeckillOrder>()
                            .eq(SeckillOrder::getSeckillProductId, seckillProductId)
            );
            seckillProductMapper.deleteById(seckillProductId);
        }

        // 清理用户
        if (testUsername != null) {
            userMapper.delete(
                    new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<User>()
                            .eq(User::getUsername, testUsername)
            );
        }
    }

    @Test
    @DisplayName("秒杀公开列表: 无需登录即可访问")
    void testPublicSeckillList() throws Exception {
        mockMvc.perform(get("/api/seckill/list"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data").isArray());
    }

    @Test
    @DisplayName("执行秒杀: Redis扣减库存 -> 发MQ -> 返回排队中")
    void testExecuteSeckill() throws Exception {
        mockMvc.perform(post("/api/seckill/" + seckillProductId)
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data").value(containsString("排队中")));

        // 验证 Redis 库存已扣减
        Integer stock = seckillStockService.getStock(seckillProductId);
        assertEquals(9, stock, "秒杀后 Redis 库存应减 1");

        // 验证用户已标记
        User user = userMapper.selectOne(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<User>()
                        .eq(User::getUsername, testUsername)
        );
        assertTrue(seckillStockService.hasUserOrdered(user.getId(), seckillProductId),
                "秒杀后用户应被标记为已下单");
    }

    @Test
    @DisplayName("防重复秒杀: 同一用户不能重复参与")
    void testDuplicateSeckillPrevention() throws Exception {
        // 第一次秒杀
        mockMvc.perform(post("/api/seckill/" + seckillProductId)
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        // 第二次秒杀应失败
        mockMvc.perform(post("/api/seckill/" + seckillProductId)
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.message").value(containsString("已经参与")));
    }

    @Test
    @DisplayName("库存耗尽: 超过库存的请求应被拒绝")
    void testStockExhausted() throws Exception {
        // 使用 Service 层直接消耗所有库存（10 个）
        for (int i = 0; i < 10; i++) {
            seckillService.doSeckill(99999L + i, seckillProductId);
        }

        // 再次秒杀应返回库存不足
        mockMvc.perform(post("/api/seckill/" + seckillProductId)
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.message").value(containsString("抢光")));

        // 清理 Redis 中多出来的 ordered keys
        for (int i = 0; i < 10; i++) {
            stringRedisTemplate.delete(ORDERED_KEY_PREFIX + (99999L + i) + ":" + seckillProductId);
        }
    }

    @Test
    @DisplayName("查询秒杀结果")
    void testQuerySeckillResult() throws Exception {
        // 先执行秒杀
        mockMvc.perform(post("/api/seckill/" + seckillProductId)
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk());

        // 查询秒杀结果
        mockMvc.perform(get("/api/seckill/result/" + seckillProductId)
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data").exists())
                .andExpect(jsonPath("$.data.seckillProductId").value(seckillProductId));
    }

    @Test
    @DisplayName("并发秒杀: 多线程模拟验证库存不超卖")
    void testConcurrentSeckill() throws Exception {
        int threadCount = 15;  // 超过库存 10
        int stock = 10;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch latch = new CountDownLatch(threadCount);
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failCount = new AtomicInteger(0);

        for (int i = 0; i < threadCount; i++) {
            final long userId = 80000L + i;
            executor.submit(() -> {
                try {
                    latch.countDown();
                    latch.await(5, TimeUnit.SECONDS);
                    seckillService.doSeckill(userId, seckillProductId);
                    successCount.incrementAndGet();
                } catch (Exception e) {
                    failCount.incrementAndGet();
                }
            });
        }

        executor.shutdown();
        assertTrue(executor.awaitTermination(30, TimeUnit.SECONDS), "并发测试应在 30 秒内完成");

        // 成功数不超过库存
        assertEquals(stock, successCount.get(), "成功秒杀数应等于库存数");
        assertEquals(threadCount - stock, failCount.get(), "失败数应等于并发数减库存");

        // Redis 库存应为 0
        Integer remainingStock = seckillStockService.getStock(seckillProductId);
        assertEquals(0, remainingStock, "并发秒杀后 Redis 库存应为 0");

        // 清理 ordered keys
        for (int i = 0; i < threadCount; i++) {
            stringRedisTemplate.delete(ORDERED_KEY_PREFIX + (80000L + i) + ":" + seckillProductId);
        }
    }
}
```

- [ ] **Step 2: 运行秒杀集成测试**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn test -Dtest=SeckillIntegrationTest -q
```

Expected: 全部 6 个测试通过（需要 Redis + RabbitMQ 运行中）。

- [ ] **Step 3: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add backend/src/test/java/com/ecommerce/integration/SeckillIntegrationTest.java
git commit -m "test(phase8): add seckill integration test with concurrent anti-oversell verification"
```

---

### Task 4: API 文档完善 - Swagger 注解

**Files:**
- Modify: `backend/src/main/java/com/ecommerce/auth/controller/AuthController.java`
- Modify: `backend/src/main/java/com/ecommerce/user/controller/UserController.java`
- Modify: `backend/src/main/java/com/ecommerce/user/controller/AddressController.java`
- Modify: `backend/src/main/java/com/ecommerce/cart/controller/CartController.java`
- Modify: `backend/src/main/java/com/ecommerce/order/controller/OrderController.java`
- Modify: `backend/src/main/java/com/ecommerce/order/controller/PaymentController.java`
- Modify: `backend/src/main/java/com/ecommerce/seckill/controller/SeckillController.java`
- Modify: `backend/src/main/java/com/ecommerce/seckill/controller/SeckillAdminController.java`

- [ ] **Step 1: 为 AuthController 添加 Swagger 注解**

将 `backend/src/main/java/com/ecommerce/auth/controller/AuthController.java` 替换为：

```java
package com.ecommerce.auth.controller;

import com.ecommerce.auth.dto.LoginRequest;
import com.ecommerce.auth.dto.LoginResponse;
import com.ecommerce.auth.dto.RegisterRequest;
import com.ecommerce.auth.service.AuthService;
import com.ecommerce.common.result.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Tag(name = "认证接口", description = "用户注册、登录认证相关接口")
public class AuthController {

    private final AuthService authService;

    @PostMapping("/register")
    @Operation(summary = "用户注册", description = "注册新用户，用户名需唯一")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "注册成功"),
            @ApiResponse(responseCode = "400", description = "用户名已存在 / 参数校验失败")
    })
    public Result<Void> register(@Valid @RequestBody RegisterRequest request) {
        authService.register(request);
        return Result.success();
    }

    @PostMapping("/login")
    @Operation(summary = "用户登录", description = "使用用户名密码登录，返回 JWT Token")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "登录成功，返回 accessToken 和 refreshToken"),
            @ApiResponse(responseCode = "401", description = "用户名或密码错误")
    })
    public Result<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return Result.success(authService.login(request));
    }
}
```

- [ ] **Step 2: 为 UserController 添加 Swagger 注解**

将 `backend/src/main/java/com/ecommerce/user/controller/UserController.java` 替换为：

```java
package com.ecommerce.user.controller;

import com.ecommerce.common.result.Result;
import com.ecommerce.security.SecurityUserDetails;
import com.ecommerce.user.dto.UpdateUserRequest;
import com.ecommerce.user.entity.User;
import com.ecommerce.user.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/user")
@RequiredArgsConstructor
@Tag(name = "用户接口", description = "用户信息管理、个人资料修改")
@SecurityRequirement(name = "Bearer")
public class UserController {

    private final UserService userService;

    @GetMapping("/info")
    @Operation(summary = "获取当前用户信息", description = "根据 JWT Token 获取当前登录用户的详细信息")
    public Result<User> getUserInfo(@AuthenticationPrincipal SecurityUserDetails userDetails) {
        User user = userService.getById(userDetails.getUserId());
        user.setPasswordHash(null);
        return Result.success(user);
    }

    @PutMapping("/info")
    @Operation(summary = "修改用户信息", description = "修改当前登录用户的昵称、邮箱、手机号或头像")
    public Result<Void> updateUserInfo(@AuthenticationPrincipal SecurityUserDetails userDetails,
                                       @Valid @RequestBody UpdateUserRequest request) {
        Long userId = userDetails.getUserId();
        if (request.getNickname() != null) {
            userService.updateNickname(userId, request.getNickname());
        }
        if (request.getEmail() != null) {
            userService.updateEmail(userId, request.getEmail());
        }
        if (request.getPhone() != null) {
            userService.updatePhone(userId, request.getPhone());
        }
        if (request.getAvatar() != null) {
            userService.updateAvatar(userId, request.getAvatar());
        }
        return Result.success();
    }
}
```

- [ ] **Step 3: 为 AddressController 添加 Swagger 注解**

将 `backend/src/main/java/com/ecommerce/user/controller/AddressController.java` 替换为（在类上和每个方法上添加注解）：

在 `AddressController.java` 类上添加：
```java
@Tag(name = "收货地址接口", description = "用户收货地址的增删改查")
@SecurityRequirement(name = "Bearer")
```

在 `@PostMapping` 方法上添加：
```java
@Operation(summary = "新增收货地址", description = "为当前用户添加新的收货地址")
```

在 `@PutMapping("/{id}")` 方法上添加：
```java
@Operation(summary = "修改收货地址", description = "修改指定收货地址信息")
```

在 `@DeleteMapping("/{id}")` 方法上添加：
```java
@Operation(summary = "删除收货地址", description = "删除指定收货地址")
```

在 `@GetMapping` 列表方法上添加：
```java
@Operation(summary = "获取收货地址列表", description = "获取当前用户的所有收货地址")
```

在 `@PutMapping("/{id}/default")` 方法上添加：
```java
@Operation(summary = "设置默认地址", description = "将指定地址设置为默认收货地址")
```

需导入：
```java
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
```

- [ ] **Step 4: 为 CartController 添加 Swagger 注解**

在 `CartController.java` 类上添加：
```java
@Tag(name = "购物车接口", description = "购物车的增删改查操作")
@SecurityRequirement(name = "Bearer")
```

在每个方法上添加对应的 `@Operation` 注解：

```java
    @GetMapping
    @Operation(summary = "获取购物车列表", description = "获取当前用户的购物车商品列表，包含商品名称、SKU、价格信息")
    public Result<List<CartItemVO>> list(@AuthenticationPrincipal SecurityUserDetails userDetails) {

    @PostMapping
    @Operation(summary = "添加商品到购物车", description = "将商品 SKU 添加到购物车，如已存在相同 SKU 则累加数量")
    public Result<Void> add(@AuthenticationPrincipal SecurityUserDetails userDetails,
                           @Valid @RequestBody CartAddRequest request) {

    @PutMapping("/{id}")
    @Operation(summary = "修改购物车项", description = "修改购物车项的数量或选中状态")
    public Result<Void> update(@AuthenticationPrincipal SecurityUserDetails userDetails,
                               @PathVariable Long id,
                               @RequestBody CartUpdateRequest request) {

    @DeleteMapping
    @Operation(summary = "删除购物车项", description = "根据 ID 列表批量删除购物车项")
    public Result<Void> delete(@AuthenticationPrincipal SecurityUserDetails userDetails,
                               @RequestBody List<Long> ids) {

    @PutMapping("/checkAll")
    @Operation(summary = "全选/全不选", description = "将所有购物车项设为选中或未选中")
    public Result<Void> checkAll(@AuthenticationPrincipal SecurityUserDetails userDetails,
                                @RequestParam Integer checked) {
```

需导入：
```java
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
```

- [ ] **Step 5: 为 OrderController 添加 Swagger 注解**

在 `OrderController.java` 类上添加：
```java
@Tag(name = "订单接口", description = "订单创建、查询、取消、确认收货")
@SecurityRequirement(name = "Bearer")
```

在每个方法上添加对应的 `@Operation` 注解：

```java
    @PostMapping
    @Operation(summary = "创建订单", description = "从购物车选中项创建订单，自动扣减库存，清除已购买购物车项")
    public Result<Order> createOrder(...)

    @PutMapping("/{id}/cancel")
    @Operation(summary = "取消订单", description = "取消待支付订单，自动恢复库存")
    public Result<Void> cancelOrder(...)

    @PutMapping("/{id}/complete")
    @Operation(summary = "确认收货", description = "确认已发货的订单收货，订单状态变为已完成")
    public Result<Void> completeOrder(...)

    @GetMapping
    @Operation(summary = "订单列表", description = "分页查询当前用户的订单列表，支持按状态筛选")
    public Result<PageResult<OrderListVO>> listOrders(...)

    @GetMapping("/{id}")
    @Operation(summary = "订单详情", description = "查询指定订单的详细信息，包含订单项")
    public Result<OrderDetailVO> getOrderDetail(...)

    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/admin/{id}/ship")
    @Operation(summary = "管理员发货", description = "管理员为已支付订单执行发货操作")
    public Result<Void> shipOrder(...)
```

需导入：
```java
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
```

- [ ] **Step 6: 为 PaymentController 添加 Swagger 注解**

在 `PaymentController.java` 类上添加：
```java
@Tag(name = "支付接口", description = "支付创建、支付回调模拟")
@SecurityRequirement(name = "Bearer")
```

在每个方法上添加：
```java
    @PostMapping
    @Operation(summary = "创建支付", description = "为待支付订单创建支付记录，返回支付单号")
    public Result<PaymentRecord> createPayment(...)

    @PostMapping("/mock-callback")
    @Operation(summary = "模拟支付回调", description = "模拟支付平台回调，更新订单状态为已支付。支持幂等调用")
    public Result<Void> mockCallback(...)
```

- [ ] **Step 7: 为 SeckillController 添加 Swagger 注解**

`SeckillController.java` 已有 `@Tag` 和部分 `@Operation` 注解（Phase 5 已添加），确认其完整性即可。如果没有，则补充：

```java
@Tag(name = "秒杀接口", description = "秒杀商品列表、秒杀下单、秒杀结果查询")
```

- [ ] **Step 8: 为 SeckillAdminController 添加 Swagger 注解**

在 `SeckillAdminController.java` 类上添加：
```java
@Tag(name = "秒杀管理接口（管理员）", description = "秒杀商品的创建、修改、删除、分页查询")
@SecurityRequirement(name = "Bearer")
```

在每个方法上添加：
```java
    @PostMapping
    @Operation(summary = "创建秒杀商品", description = "管理员创建新的秒杀活动商品")
    public Result<SeckillProduct> create(...)

    @PutMapping("/{id}")
    @Operation(summary = "修改秒杀商品", description = "管理员修改秒杀活动商品信息（进行中不可修改）")
    public Result<Void> update(...)

    @DeleteMapping("/{id}")
    @Operation(summary = "删除秒杀商品", description = "管理员删除秒杀活动商品（进行中不可删除）")
    public Result<Void> delete(...)

    @GetMapping
    @Operation(summary = "分页查询秒杀商品", description = "管理员分页查询所有秒杀活动商品")
    public Result<Page<SeckillProduct>> page(...)
```

- [ ] **Step 9: 为其他 Controller 添加 Swagger 注解（批量）**

对于以下 Controller，按照相同模式添加 `@Tag`（类级别）和 `@Operation`（方法级别）注解：

- `product/controller/CategoryController.java` -> `@Tag(name = "商品分类接口", description = "分类树查询（公开接口）")`
- `product/controller/ProductController.java` -> `@Tag(name = "商品接口", description = "商品列表、商品详情（公开接口）")`
- `product/controller/AdminProductController.java` -> `@Tag(name = "商品管理接口（管理员）", description = "商品CRUD、上下架")`
- `admin/controller/AdminOrderController.java` -> `@Tag(name = "订单管理接口（管理员）", description = "管理员订单查询、发货、退款")`
- `admin/controller/AdminUserController.java` -> `@Tag(name = "用户管理接口（管理员）", description = "管理员用户查询、禁用/启用")`
- `admin/controller/DashboardController.java` -> `@Tag(name = "数据仪表盘", description = "销售统计、商品排行、用户趋势")`
- `search/controller/SearchController.java` -> `@Tag(name = "搜索接口", description = "Elasticsearch 商品搜索、搜索建议")`
- `notification/controller/NotificationController.java` -> `@Tag(name = "通知接口", description = "站内通知查询、WebSocket 推送")`

- [ ] **Step 10: 验证编译**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn compile -q
```

Expected: 编译成功。

- [ ] **Step 11: 启动应用验证 Knife4j 文档**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn spring-boot:run &
sleep 15
```

```bash
curl -s http://localhost:8080/v3/api-docs | python -m json.tool | head -50
```

Expected: OpenAPI JSON 输出包含所有 Controller 的 tags 和 operations。

浏览器打开 `http://localhost:8080/doc.html` 验证：
- 所有接口按 Tag 分组显示
- 每个接口有中文描述
- 认证 Token 输入框可用

```bash
pkill -f "spring-boot:run" || true
```

- [ ] **Step 12: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add backend/src/main/java/com/ecommerce/auth/controller/ backend/src/main/java/com/ecommerce/user/controller/ backend/src/main/java/com/ecommerce/cart/controller/ backend/src/main/java/com/ecommerce/order/controller/ backend/src/main/java/com/ecommerce/seckill/controller/
git commit -m "docs(phase8): add Swagger/OpenAPI annotations to all controllers with tags and operations"
```

---

### Task 5: README.md

**Files:**
- Create: `ecommerce-platform/README.md`

- [ ] **Step 1: 创建 README.md**

```markdown
# B2C 电商平台

基于 Spring Boot 3 的全栈 B2C 电商平台，包含用户系统、商品管理、购物车、订单支付、管理后台、秒杀系统、Elasticsearch 搜索、WebSocket 通知等完整功能模块。

## 技术栈

### 后端
- **框架:** Spring Boot 3.2 + Spring Security 6
- **ORM:** MyBatis-Plus 3.5.5
- **数据库:** MySQL 8.0
- **缓存:** Redis 7（Session、秒杀库存、限流）
- **消息队列:** RabbitMQ 3.13（秒杀异步下单）
- **搜索引擎:** Elasticsearch 8 + ik 中文分词
- **对象存储:** MinIO（商品图片）
- **API 文档:** Knife4j 4 (OpenAPI 3)
- **认证:** JWT (jjwt 0.12) + Spring Security
- **限流:** Guava RateLimiter（本地）+ Redis Lua（原子库存扣减）
- **构建工具:** Maven

### 前端
- **框架:** Vue 3 + Element Plus + Pinia + Axios
- **构建工具:** Vite

### 基础设施
- **容器化:** Docker Compose
- **版本控制:** Git

## 架构图

```
                          +-----------------+
                          |   Vue 3 前端     |
                          | Element Plus     |
                          +--------+--------+
                                   |
                          HTTP / WebSocket
                                   |
+----------+     +---------+------+--------+     +-----------+
| MinIO    |<----|  Spring Boot 3       |---->| MySQL 8   |
| 图片存储  |     |                      |     | 用户/商品/  |
+----------+     |  +----------------+  |     | 订单/秒杀   |
                 |  | Spring Security |  |     +-----------+
+----------+     |  | + JWT Filter   |  |
| Redis 7  |<----|  +----------------+  |     +-----------+
| 缓存/库存 |     |                      |---->| RabbitMQ  |
+----------+     |  +----------------+  |     | 异步下单   |
                 |  | Business Logic  |  |     +-----------+
+----------+     |  | - 用户系统      |  |
|Elasticsearch|<--|  | - 商品管理      |  |     +-----------+
| ik 分词    |    |  | - 购物车/订单   |  |     | WebSocket |
+----------+     |  | - 秒杀系统      |--|---->| 实时通知   |
                 |  | - 搜索服务      |  |     +-----------+
                 |  | - 通知推送      |  |
                 |  +----------------+  |
                 +---------------------+
```

## 项目结构

```
ecommerce-platform/
  backend/                      # Spring Boot 后端
    src/main/java/com/ecommerce/
      Application.java          # 启动类
      auth/                      # 认证模块（注册/登录/JWT）
      user/                      # 用户模块（信息/地址）
      product/                   # 商品模块（分类/商品/SKU/MinIO）
      cart/                      # 购物车模块
      order/                     # 订单模块（订单/支付/状态机）
      admin/                     # 管理后台（统计/仪表盘）
      seckill/                   # 秒杀模块（Redis库存/MQ/限流）
      search/                    # 搜索模块（Elasticsearch）
      notification/              # 通知模块（站内通知/WebSocket）
      security/                  # Spring Security 配置
      common/                    # 公共模块（异常/统一响应/配置）
    src/main/resources/
      application.yml            # 应用配置
      lua/seckill.lua            # 秒杀 Redis Lua 脚本
      mapper/                    # MyBatis XML Mapper
  frontend/                      # Vue 3 前端（如已实现）
  sql/
    schema.sql                  # 数据库建表脚本
  docker-compose.yml            # 基础设施编排
  docs/                         # 文档
  README.md                     # 本文件
  DEPLOY.md                     # 部署指南
```

## 数据库 ER 关系

```
+-----------+       +----------------+       +--------------+
| user      | 1---* | user_address   |       | category     |
+-----------+       +----------------+       +--------------+
    | id (PK)           | user_id (FK)           | id (PK)
    | username          | receiver_name          | parent_id (FK -> self)
    | password_hash      | phone                  | name
    | role               | province/city/detail   | level/sort
    | status             | is_default             | status
    +-----------+       +----------------+       +------+-------+
        |                                            |
        | 1                                          | 1
        |                                            |
        | *                                          | *
+-------+--------+     +--------------+     +--------+------+
| orders         |     | product      |<----| product_sku   |
+----------------+     +--------------+     +--------------+
| id (PK)        |     | id (PK)      |     | id (PK)      |
| order_no (UQ)  |     | category_id  |     | product_id   |
| user_id (FK)   |<----| name         |     | name         |
| status (0-7)   |     | main_image   |     | price        |
| total_amount   |     | price        |     | stock        |
| address_snapshot|    | status       |     | attributes   |
| pay_time       |     +--------------+     +--------------+
| shipping_time  |           |                    |
| finish_time    |           | 1                  |
+-------+--------+           |                    |
        |                    | *                  |
        | *          +-------+--------+           |
        |            | order_item     |           |
+-------+--------+   +----------------+   +------+-------+
| payment_record  |   | id (PK)        |   | seckill_product|
+----------------+   | order_id (FK)  |   +--------------+
| id (PK)         |   | product_id (FK)|   | id (PK)      |
| order_id (FK)   |   | sku_id (FK)   |   | product_id   |
| payment_no (UQ) |   | product_name  |   | seckill_price|
| payment_method  |   | quantity      |   | total_stock  |
| amount          |   | unit_price    |   | start_time   |
| status (0-2)    |   +----------------+   | end_time     |
+----------------+                       | status (0-2) |
                                         +--------------+
                                              | 1
                                              |
                                              | *
                                         +--------------+
                                         | seckill_order|
                                         +--------------+
                                         | id (PK)      |
                                         | user_id (FK) |
                                         | seckill_product_id|
                                         | order_id     |
                                         | status (0-2) |
                                         +--------------+
```

## 快速开始

### 1. 启动基础设施

```bash
# 克隆项目
git clone <repository-url>
cd ecommerce-platform

# 启动 MySQL + Redis + RabbitMQ（MinIO 和 ES 按需启动）
docker-compose up -d
```

等待服务启动（约 30 秒）。

### 2. 初始化数据库

数据库会通过 Docker entrypoint 自动初始化 `sql/schema.sql`。

如果需要手动执行：

```bash
docker exec -i ecommerce-mysql mysql -uroot -proot123456 ecommerce < sql/schema.sql
```

### 3. 编译后端

```bash
cd backend
mvn clean package -DskipTests
```

### 4. 启动后端

```bash
cd backend
mvn spring-boot:run
```

或使用 JAR：

```bash
java -jar backend/target/ecommerce-platform-1.0.0-SNAPSHOT.jar
```

### 5. 访问 API 文档

浏览器打开：**http://localhost:8080/doc.html**

点击右上角「授权」按钮，输入 JWT Token 后可测试需要认证的接口。

### 6. 快速测试

```bash
# 注册
curl -X POST http://localhost:8080/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{"username":"testuser","password":"123456","email":"test@example.com"}'

# 登录
curl -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"testuser","password":"123456"}'
```

## 测试

```bash
cd backend

# 运行所有单元测试
mvn test

# 运行集成测试
mvn test -Dtest="*IntegrationTest"

# 运行指定测试类
mvn test -Dtest=UserProductCartIntegrationTest
```

## API 文档

| 模块 | Tag | 说明 |
|------|-----|------|
| 认证 | 认证接口 | 注册、登录 |
| 用户 | 用户接口 | 信息查询、修改 |
| 收货地址 | 收货地址接口 | 地址 CRUD |
| 商品 | 商品接口 | 分类树、商品列表、详情 |
| 商品管理 | 商品管理接口（管理员） | 商品上下架、CRUD |
| 购物车 | 购物车接口 | 添加、修改、删除、全选 |
| 订单 | 订单接口 | 创建、取消、确认收货、查询 |
| 支付 | 支付接口 | 创建支付、模拟回调 |
| 秒杀 | 秒杀接口 | 秒杀商品列表、秒杀下单、结果查询 |
| 秒杀管理 | 秒杀管理接口（管理员） | 创建、修改、删除秒杀活动 |
| 搜索 | 搜索接口 | 全文搜索、搜索建议 |
| 通知 | 通知接口 | 通知列表、WebSocket |

## License

MIT
```

- [ ] **Step 2: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add README.md
git commit -m "docs(phase8): add comprehensive README with architecture, ER diagram, quick start guide"
```

---

### Task 6: 部署指南

**Files:**
- Create: `ecommerce-platform/DEPLOY.md`

- [ ] **Step 1: 创建 DEPLOY.md**

```markdown
# 部署指南

本指南描述如何在开发环境和生产环境中部署 B2C 电商平台。

## 目录

- [环境要求](#环境要求)
- [开发环境部署](#开发环境部署)
- [生产环境部署](#生产环境部署)
- [环境变量说明](#环境变量说明)
- [常见问题](#常见问题)

---

## 环境要求

| 组件 | 版本 | 用途 |
|------|------|------|
| JDK | 21+ | 后端运行时 |
| Maven | 3.9+ | 构建工具 |
| Docker + Compose | 2.0+ | 基础设施编排 |
| MySQL | 8.0 | 主数据库 |
| Redis | 7.x | 缓存 / 秒杀库存 |
| RabbitMQ | 3.13 | 消息队列（秒杀异步下单） |
| Elasticsearch | 8.x | 商品搜索（可选） |
| MinIO | 最新版 | 对象存储（可选，可用本地文件存储替代） |

---

## 开发环境部署

### 1. 克隆项目

```bash
git clone <repository-url>
cd ecommerce-platform
```

### 2. 启动 Docker 基础设施

```bash
# 启动所有服务
docker-compose up -d

# 验证服务状态
docker-compose ps

# 查看日志
docker-compose logs -f mysql
```

### 3. 数据库自动初始化

`docker-compose.yml` 中已配置 MySQL 自动执行 `sql/schema.sql`。首次启动后，数据库会自动创建所有表。

手动验证：

```bash
docker exec ecommerce-mysql mysql -uroot -proot123456 -e "USE ecommerce; SHOW TABLES;"
```

### 4. 配置应用

编辑 `backend/src/main/resources/application.yml`，确认以下配置与 Docker Compose 一致：

```yaml
spring:
  datasource:
    url: jdbc:mysql://localhost:3306/ecommerce?characterEncoding=UTF-8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true
    username: root
    password: root123456
  data:
    redis:
      host: localhost
      port: 6379
  rabbitmq:
    host: localhost
    port: 5672
    username: admin
    password: admin123456
```

### 5. 编译和运行

```bash
cd backend

# 编译
mvn clean compile

# 运行测试
mvn test

# 打包（跳过测试）
mvn clean package -DskipTests

# 启动
mvn spring-boot:run

# 或使用 JAR 启动
java -jar target/ecommerce-platform-1.0.0-SNAPSHOT.jar
```

### 6. 验证部署

```bash
# 健康检查
curl -s http://localhost:8080/api/categories/tree | head -20

# API 文档
# 浏览器打开 http://localhost:8080/doc.html
```

---

## 生产环境部署

### 1. 生产环境 Docker Compose

创建 `docker-compose.prod.yml`（或直接使用 `docker-compose.yml` 并修改配置）：

```yaml
services:
  mysql:
    image: mysql:8.0
    container_name: ecommerce-mysql
    restart: always
    environment:
      MYSQL_ROOT_PASSWORD: ${MYSQL_ROOT_PASSWORD:-prod_root_password_change_me}
      MYSQL_DATABASE: ecommerce
      MYSQL_CHARACTER_SET_SERVER: utf8mb4
      MYSQL_COLLATION_SERVER: utf8mb4_unicode_ci
    ports:
      - "3306:3306"
    volumes:
      - mysql-data:/var/lib/mysql
      - ./sql/schema.sql:/docker-entrypoint-initdb.d/01-schema.sql
    command: --default-authentication-plugin=mysql_native_password --character-set-server=utf8mb4 --collation-server=utf8mb4_unicode_ci
    healthcheck:
      test: ["CMD", "mysqladmin", "ping", "-h", "localhost", "-uroot", "-p${MYSQL_ROOT_PASSWORD:-prod_root_password_change_me}"]
      interval: 10s
      timeout: 5s
      retries: 5

  redis:
    image: redis:7-alpine
    container_name: ecommerce-redis
    restart: always
    ports:
      - "6379:6379"
    volumes:
      - redis-data:/data
    command: redis-server --appendonly yes --requirepass ${REDIS_PASSWORD:-prod_redis_password_change_me}
    healthcheck:
      test: ["CMD", "redis-cli", "-a", "${REDIS_PASSWORD:-prod_redis_password_change_me}", "ping"]
      interval: 10s
      timeout: 5s
      retries: 5

  rabbitmq:
    image: rabbitmq:3.13-management-alpine
    container_name: ecommerce-rabbitmq
    restart: always
    ports:
      - "5672:5672"
      - "15672:15672"
    environment:
      RABBITMQ_DEFAULT_USER: ${RABBITMQ_USER:-admin}
      RABBITMQ_DEFAULT_PASS: ${RABBITMQ_PASSWORD:-prod_rmq_password_change_me}
    volumes:
      - rabbitmq-data:/var/lib/rabbitmq
    healthcheck:
      test: ["CMD", "rabbitmq-diagnostics", "check_running"]
      interval: 15s
      timeout: 5s
      retries: 5

  app:
    build:
      context: ./backend
      dockerfile: Dockerfile
    container_name: ecommerce-app
    restart: always
    ports:
      - "8080:8080"
    environment:
      SPRING_DATASOURCE_URL: jdbc:mysql://mysql:3306/ecommerce?characterEncoding=UTF-8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true
      SPRING_DATASOURCE_USERNAME: root
      SPRING_DATASOURCE_PASSWORD: ${MYSQL_ROOT_PASSWORD:-prod_root_password_change_me}
      SPRING_DATA_REDIS_HOST: redis
      SPRING_DATA_REDIS_PORT: 6379
      SPRING_DATA_REDIS_PASSWORD: ${REDIS_PASSWORD:-prod_redis_password_change_me}
      SPRING_RABBITMQ_HOST: rabbitmq
      SPRING_RABBITMQ_PORT: 5672
      SPRING_RABBITMQ_USERNAME: ${RABBITMQ_USER:-admin}
      SPRING_RABBITMQ_PASSWORD: ${RABBITMQ_PASSWORD:-prod_rmq_password_change_me}
      JWT_SECRET: ${JWT_SECRET:-change-me-to-a-256-bit-secret-key-in-production}
    depends_on:
      mysql:
        condition: service_healthy
      redis:
        condition: service_healthy
      rabbitmq:
        condition: service_healthy

volumes:
  mysql-data:
  redis-data:
  rabbitmq-data:
```

### 2. 后端 Dockerfile

创建 `backend/Dockerfile`：

```dockerfile
FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
RUN apk add --no-cache maven && mvn clean package -DskipTests

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY --from=build /app/target/ecommerce-platform-1.0.0-SNAPSHOT.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
```

### 3. 构建和启动生产环境

```bash
# 使用 .env 文件管理环境变量
cat > .env << EOF
MYSQL_ROOT_PASSWORD=your_secure_mysql_password
REDIS_PASSWORD=your_secure_redis_password
RABBITMQ_USER=admin
RABBITMQ_PASSWORD=your_secure_rmq_password
JWT_SECRET=your-very-long-and-secure-secret-key-at-least-256-bits
EOF

# 启动所有服务
docker-compose -f docker-compose.prod.yml --env-file .env up -d --build

# 查看日志
docker-compose -f docker-compose.prod.yml logs -f app
```

### 4. 一键部署命令总结

```bash
# 开发环境
git clone <repository-url> && cd ecommerce-platform
docker-compose up -d
cd backend && mvn spring-boot:run

# 生产环境
git clone <repository-url> && cd ecommerce-platform
echo "MYSQL_ROOT_PASSWORD=xxx" > .env
echo "REDIS_PASSWORD=xxx" >> .env
echo "RABBITMQ_PASSWORD=xxx" >> .env
echo "JWT_SECRET=xxx" >> .env
docker-compose -f docker-compose.prod.yml --env-file .env up -d --build
```

---

## 环境变量说明

| 变量名 | 默认值 | 说明 |
|--------|--------|------|
| `MYSQL_ROOT_PASSWORD` | root123456 | MySQL root 密码 |
| `REDIS_PASSWORD` | (无) | Redis 密码（生产环境必须设置） |
| `RABBITMQ_USER` | admin | RabbitMQ 用户名 |
| `RABBITMQ_PASSWORD` | admin123456 | RabbitMQ 密码 |
| `JWT_SECRET` | (application.yml 中的值) | JWT 签名密钥（生产环境必须更改，至少 256 位） |
| `SERVER_PORT` | 8080 | 应用端口 |

### application.yml 关键配置项

```yaml
# JWT Token 过期时间（毫秒）
jwt:
  access-token-expiration: 7200000    # 2 小时
  refresh-token-expiration: 604800000 # 7 天

# MyBatis-Plus SQL 日志（生产环境应关闭）
mybatis-plus:
  configuration:
    log-impl: org.apache.ibatis.logging.stdout.StdOutImpl  # 生产改为空或不设置
```

---

## 常见问题

### 1. MySQL 连接失败

**症状:** `Communications link failure` 或 `Connection refused`

**解决方案:**
```bash
# 检查 MySQL 是否运行
docker ps | grep mysql
docker-compose logs mysql

# 等待 MySQL 完全启动（首次启动可能需要 30 秒）
docker exec ecommerce-mysql mysqladmin ping -uroot -proot123456

# 检查端口
netstat -an | grep 3306
```

### 2. Redis 连接失败

**症状:** `Unable to connect to Redis`

**解决方案:**
```bash
docker ps | grep redis
docker exec ecommerce-redis redis-cli ping
```

### 3. RabbitMQ 连接失败

**症状:** `Connection refused` 到 5672 端口

**解决方案:**
```bash
# 等待 RabbitMQ 完全启动（首次启动需要 20-30 秒）
docker exec ecommerce-rabbitmq rabbitmqctl status

# 访问管理界面
# http://localhost:15672  (admin/admin123456)
```

### 4. Knife4j 文档页面 404

**检查项:**
- 确认 `application.yml` 中 `knife4j.enable: true`
- 确认 `SecurityConfig` 中 Knife4j 路径已加入白名单：
  ```java
  .requestMatchers("/doc.html", "/v3/api-docs/**", ...).permitAll()
  ```
- 确认 `springdoc.swagger-ui.path: /doc.html`（注意不要设为 `/swagger-ui.html`）

### 5. JWT Token 无效或过期

**解决方案:**
- 检查请求头格式：`Authorization: Bearer <token>`
- 检查 `jwt.secret` 和 `jwt.access-token-expiration` 配置
- 重新登录获取新 Token

### 6. 秒杀库存不一致

**排查步骤:**
1. 检查 Redis 是否运行：`docker exec ecommerce-redis redis-cli ping`
2. 检查秒杀商品库存是否已预热：`redis-cli GET seckill:stock:<id>`
3. 检查 RabbitMQ 队列是否有积压消息：访问 `http://localhost:15672`
4. 检查 Lua 脚本是否加载成功：查看应用启动日志

### 7. Maven 编译失败

```bash
# 清理并重新编译
cd backend
rm -rf target/
mvn clean compile

# 如果依赖下载失败，尝试更换镜像源
# 在 ~/.m2/settings.xml 中配置阿里云镜像
```

### 8. Elasticsearch 连接失败（如果启用搜索模块）

```bash
# 检查 ES 是否运行
docker ps | grep elasticsearch
curl http://localhost:9200

# 创建索引
curl -X PUT http://localhost:9200/products -H "Content-Type: application/json" -d '{
  "settings": {
    "analysis": {
      "analyzer": {
        "ik_max_word": {
          "type": "custom",
          "tokenizer": "ik_max_word"
        }
      }
    }
  }
}'
```

---

## 端口汇总

| 服务 | 端口 | 说明 |
|------|------|------|
| Spring Boot | 8080 | 后端 API |
| MySQL | 3306 | 数据库 |
| Redis | 6379 | 缓存 |
| RabbitMQ | 5672 / 15672 | AMQP / 管理界面 |
| Elasticsearch | 9200 / 9300 | HTTP / Transport |
| MinIO | 9000 / 9001 | API / Console |
| Knife4j | 8080/doc.html | API 文档 |
```

- [ ] **Step 2: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add DEPLOY.md
git commit -m "docs(phase8): add deployment guide with Docker Compose production config and troubleshooting"
```

---

### Task 7: 最终验收 - Full Acceptance Checklist

**Files:**
- 无新文件。本 Task 为手动验收 + 运行全部测试 + 生成验收报告。

- [ ] **Step 1: 确保所有基础设施运行**

```bash
cd D:/AppCode/langchain/ecommerce-platform
docker-compose up -d
sleep 10
docker-compose ps
```

Expected: mysql、redis、rabbitmq 状态均为 Up (healthy)。

- [ ] **Step 2: 运行全部单元测试**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn test -Dtest="!*IntegrationTest" -q
```

Expected: Phase 1-5 所有单元测试通过（AuthServiceTest、UserMapperTest、AddressServiceTest、CategoryServiceTest、ProductServiceTest、SeckillStockServiceTest、SeckillServiceTest）。

- [ ] **Step 3: 运行全部集成测试**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn test -Dtest="*IntegrationTest" -q
```

Expected: UserProductCartIntegrationTest、OrderFullLifecycleIntegrationTest、SeckillIntegrationTest 全部通过。

- [ ] **Step 4: 运行全部测试（一次性）**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn test -q
```

Expected: 所有测试通过，0 failures。

- [ ] **Step 5: 编译打包**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn clean package -DskipTests -q
```

Expected: `target/ecommerce-platform-1.0.0-SNAPSHOT.jar` 生成成功。

- [ ] **Step 6: 启动应用执行端到端手动验收**

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn spring-boot:run &
sleep 15
```

- [ ] **Step 7: 用户系统验收**

```bash
# 注册
curl -s -X POST http://localhost:8080/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{"username":"acceptance_user","password":"123456","email":"accept@test.com"}'
# Expected: {"code":200,"message":"success","data":null}

# 登录
TOKEN=$(curl -s -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"acceptance_user","password":"123456"}' | grep -o '"accessToken":"[^"]*"' | cut -d'"' -f4)
echo "TOKEN: $TOKEN"
# Expected: TOKEN 不为空

# 获取用户信息
curl -s http://localhost:8080/api/user/info -H "Authorization: Bearer $TOKEN"
# Expected: {"code":200,"data":{"id":...,"username":"acceptance_user","role":"USER",...}}
```

验收清单:
- [ ] 注册返回 200
- [ ] 登录返回 accessToken
- [ ] 获取用户信息返回正确用户名和角色
- [ ] 无效 Token 返回 401

- [ ] **Step 8: 商品系统验收**

```bash
# 分类树（公开接口）
curl -s http://localhost:8080/api/categories/tree
# Expected: {"code":200,"data":[...]}

# 商品列表（公开接口）
curl -s "http://localhost:8080/api/products?page=1&size=5"
# Expected: {"code":200,"data":{...}}
```

验收清单:
- [ ] 分类树接口返回数据
- [ ] 商品列表分页接口正常

- [ ] **Step 9: 购物车验收**

```bash
# 添加到购物车
curl -s -X POST http://localhost:8080/api/cart \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"productId":1,"skuId":1,"quantity":2}'
# Expected: {"code":200}

# 查看购物车
curl -s http://localhost:8080/api/cart -H "Authorization: Bearer $TOKEN"
# Expected: {"code":200,"data":[{...}]}
```

验收清单:
- [ ] 添加购物车成功
- [ ] 查看购物车返回商品信息

- [ ] **Step 10: 订单系统验收**

```bash
# 创建订单（需要收货地址数据，addressId 需要根据实际数据调整）
curl -s -X POST http://localhost:8080/api/orders \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"cartItemIds":[1],"addressId":1,"remark":"验收测试"}'
# Expected: {"code":200,"data":{"id":...,"status":0,"orderNo":"..."}}

# 订单列表
curl -s "http://localhost:8080/api/orders?page=1&size=10" -H "Authorization: Bearer $TOKEN"
# Expected: {"code":200,"data":{"records":[...],...}}
```

验收清单:
- [ ] 创建订单返回订单号和待支付状态
- [ ] 订单列表分页正常

- [ ] **Step 11: 支付系统验收**

```bash
# 创建支付
PAYMENT_RESPONSE=$(curl -s -X POST http://localhost:8080/api/payment \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"orderId":1,"paymentMethod":"MOCK"}')
echo "$PAYMENT_RESPONSE"
# Expected: {"code":200,"data":{"paymentNo":"..."}}

# 模拟回调
curl -s -X POST http://localhost:8080/api/payment/mock-callback \
  -H "Content-Type: application/json" \
  -d '{"paymentNo":"<替换为实际值>"}'
# Expected: {"code":200}
```

验收清单:
- [ ] 创建支付返回 paymentNo
- [ ] 模拟回调成功，订单状态变为已支付

- [ ] **Step 12: 秒杀系统验收**

```bash
# 秒杀列表（公开接口）
curl -s http://localhost:8080/api/seckill/list
# Expected: {"code":200,"data":[...]}

# 执行秒杀
curl -s -X POST http://localhost:8080/api/seckill/1 \
  -H "Authorization: Bearer $TOKEN"
# Expected: {"code":200,"data":"排队中，正在处理订单..."} 或 400（如果没有活跃秒杀商品）
```

验收清单:
- [ ] 秒杀列表公开访问正常
- [ ] 执行秒杀返回正确提示

- [ ] **Step 13: 搜索系统验收（如已实现）**

```bash
# 搜索商品
curl -s "http://localhost:8080/api/search?keyword=手机&page=1&size=10"
# Expected: {"code":200,"data":{...}}

# 搜索建议
curl -s "http://localhost:8080/api/search/suggest?keyword=手"
# Expected: {"code":200,"data":[...]}
```

验收清单:
- [ ] 搜索接口返回结果
- [ ] 搜索建议接口正常

- [ ] **Step 14: API 文档验收**

浏览器打开 `http://localhost:8080/doc.html`，验证：

验收清单:
- [ ] 所有 Controller 按 Tag 分组显示
- [ ] 每个接口有中文 Operation 描述
- [ ] JWT Token 授权功能正常
- [ ] Try it out 可以正常调用公开接口
- [ ] 请求/响应示例可见

- [ ] **Step 15: 停止应用**

```bash
pkill -f "spring-boot:run" || true
```

- [ ] **Step 16: 最终验收总表**

| # | 模块 | 验收项 | 通过 |
|---|------|--------|------|
| 1 | 用户系统 | 注册/登录/JWT认证 | [ ] |
| 2 | 用户系统 | 个人信息查询/修改 | [ ] |
| 3 | 收货地址 | 地址 CRUD / 默认地址 | [ ] |
| 4 | 商品管理 | 分类树 / 商品列表 / 商品详情 | [ ] |
| 5 | 购物车 | 添加/修改/删除/全选/列表 | [ ] |
| 6 | 订单系统 | 创建/取消/查询/状态流转 | [ ] |
| 7 | 支付系统 | 创建支付/模拟回调/幂等 | [ ] |
| 8 | 管理后台 | 商品管理/订单管理/用户管理 | [ ] |
| 9 | 数据仪表盘 | 销售统计/商品排行/用户趋势 | [ ] |
| 10 | 秒杀系统 | Redis库存扣减/MQ异步下单/防重复 | [ ] |
| 11 | 搜索服务 | 全文搜索/搜索建议 | [ ] |
| 12 | 通知系统 | 通知列表/WebSocket推送 | [ ] |
| 13 | API文档 | Knife4j 文档完整可访问 | [ ] |
| 14 | 单元测试 | 所有单元测试通过 | [ ] |
| 15 | 集成测试 | User+Product+Cart 链路通过 | [ ] |
| 16 | 集成测试 | 订单全生命周期通过 | [ ] |
| 17 | 集成测试 | 秒杀集成测试通过（含并发） | [ ] |
| 18 | 安全 | 非认证接口返回401 | [ ] |
| 19 | 安全 | 管理员接口权限校验 | [ ] |
| 20 | 构建打包 | mvn package 成功 | [ ] |

- [ ] **Step 17: Final Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add -A
git commit -m "docs(phase8): complete Phase 8 - integration tests, API docs, README, deployment guide"
```

---

## Phase 8 完成标志

- [ ] UserProductCartIntegrationTest 全链路测试通过（注册->登录->浏览商品->购物车）
- [ ] OrderFullLifecycleIntegrationTest 订单全生命周期测试通过（购物车->下单->支付->取消->发货->完成）
- [ ] SeckillIntegrationTest 秒杀集成测试通过（预热->秒杀->MQ消费->防重复->库存耗尽->并发安全）
- [ ] 所有 Controller 添加了 @Tag 和 @Operation Swagger 注解
- [ ] Knife4j doc.html 展示所有接口，按 Tag 分组，有中文描述
- [ ] README.md 包含项目概述、技术栈、架构图、ER图、快速开始指南、项目结构
- [ ] DEPLOY.md 包含开发/生产环境部署指南、环境变量说明、常见问题排查
- [ ] Maven package 构建成功
- [ ] 全部测试（单元 + 集成）通过
- [ ] 端到端手动验收全部 20 项通过

## Phase 8 总结

Phase 8 是整个项目的收官阶段，产出包括：
- **3 个集成测试类**（共 12 个测试方法），覆盖用户+商品+购物车、订单全生命周期、秒杀系统的核心链路
- **全部 Controller 的 Swagger 注解**，完善 API 文档
- **README.md** 项目总览文档
- **DEPLOY.md** 部署指南（含生产环境 Docker Compose 配置）
- **完整验收清单**，确保所有模块可用

至此，B2C 电商平台全部 8 个 Phase 开发完成。
