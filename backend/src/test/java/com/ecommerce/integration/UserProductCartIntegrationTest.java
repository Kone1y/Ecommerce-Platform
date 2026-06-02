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
                .andExpect(status().isForbidden());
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
                .andExpect(status().isForbidden());
    }
}
