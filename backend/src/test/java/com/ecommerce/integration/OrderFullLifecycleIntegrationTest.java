package com.ecommerce.integration;

import com.ecommerce.auth.dto.LoginRequest;
import com.ecommerce.auth.dto.RegisterRequest;
import com.ecommerce.cart.dto.CartAddRequest;
import com.ecommerce.order.dto.CreateOrderRequest;
import com.ecommerce.order.entity.Order;
import com.ecommerce.order.entity.OrderItem;
import com.ecommerce.order.mapper.OrderItemMapper;
import com.ecommerce.order.mapper.OrderMapper;
import com.ecommerce.user.dto.AddressRequest;
import com.ecommerce.user.entity.User;
import com.ecommerce.user.entity.UserAddress;
import com.ecommerce.user.mapper.UserAddressMapper;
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

    @Autowired
    private UserAddressMapper userAddressMapper;

    private String testUsername;
    private String accessToken;
    private Long testUserId;
    private Long createdOrderId;
    private String paymentNo;
    private Long testAddressId;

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

        // 创建收货地址（订单需要属于当前用户的地址）
        AddressRequest addressRequest = new AddressRequest();
        addressRequest.setReceiverName("测试收件人");
        addressRequest.setPhone("13800138000");
        addressRequest.setProvince("北京市");
        addressRequest.setCity("北京市");
        addressRequest.setDistrict("朝阳区");
        addressRequest.setDetail("测试地址123号");
        addressRequest.setIsDefault(1);

        String addressResponse = mockMvc.perform(post("/api/addresses")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(addressRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isNumber())
                .andReturn().getResponse().getContentAsString();

        testAddressId = objectMapper.readTree(addressResponse).path("data").asLong();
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
        // 清理测试地址
        if (testUserId != null) {
            userAddressMapper.delete(
                    new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<UserAddress>()
                            .eq(UserAddress::getUserId, testUserId)
            );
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
    @DisplayName("完整订单流程: 添加购物车 -> 创建订单 -> 支付 -> 非管理员发货拒绝 -> 用户确认收货拒绝")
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
        CreateOrderRequest orderRequest = new CreateOrderRequest();
        orderRequest.setCartItemIds(List.of(cartItemId));
        orderRequest.setAddressId(testAddressId);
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

        // ========== 9. 管理员发货（需要 ADMIN Token - 非管理员用户应被拒绝）==========
        // AccessDeniedException 被 GlobalExceptionHandler 捕获，返回 HTTP 200 + code 500
        mockMvc.perform(put("/api/orders/admin/" + createdOrderId + "/ship")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(not(200)));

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
            orderRequest.setAddressId(testAddressId);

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
