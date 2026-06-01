package com.ecommerce.auth.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ecommerce.auth.dto.LoginRequest;
import com.ecommerce.auth.dto.LoginResponse;
import com.ecommerce.auth.dto.RegisterRequest;
import com.ecommerce.common.exception.BizException;
import com.ecommerce.user.entity.User;
import com.ecommerce.user.mapper.UserMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class AuthServiceTest {

    @Autowired
    private AuthService authService;

    @Autowired
    private UserMapper userMapper;

    private static final String TEST_USERNAME = "auth_test_user_" + System.currentTimeMillis();

    @AfterEach
    void cleanup() {
        userMapper.delete(new LambdaQueryWrapper<User>().eq(User::getUsername, TEST_USERNAME));
    }

    @Test
    void testRegisterSuccess() {
        RegisterRequest request = new RegisterRequest();
        request.setUsername(TEST_USERNAME);
        request.setPassword("password123");
        request.setEmail("auth_test@example.com");

        assertDoesNotThrow(() -> authService.register(request));

        User user = userMapper.selectOne(
                new LambdaQueryWrapper<User>().eq(User::getUsername, TEST_USERNAME)
        );
        assertNotNull(user);
        assertEquals(TEST_USERNAME, user.getNickname());
        assertNotNull(user.getPasswordHash());
    }

    @Test
    void testRegisterDuplicateUsername() {
        RegisterRequest request1 = new RegisterRequest();
        request1.setUsername(TEST_USERNAME);
        request1.setPassword("password123");
        authService.register(request1);

        RegisterRequest request2 = new RegisterRequest();
        request2.setUsername(TEST_USERNAME);
        request2.setPassword("different_password");

        BizException ex = assertThrows(BizException.class, () -> authService.register(request2));
        assertEquals(400, ex.getCode());
        assertEquals("用户名已存在", ex.getMessage());
    }

    @Test
    void testLoginSuccess() {
        RegisterRequest register = new RegisterRequest();
        register.setUsername(TEST_USERNAME);
        register.setPassword("password123");
        authService.register(register);

        LoginRequest login = new LoginRequest();
        login.setUsername(TEST_USERNAME);
        login.setPassword("password123");

        LoginResponse response = authService.login(login);
        assertNotNull(response.getAccessToken());
        assertNotNull(response.getRefreshToken());
        assertEquals(TEST_USERNAME, response.getUsername());
        assertEquals("USER", response.getRole());
    }

    @Test
    void testLoginWrongPassword() {
        RegisterRequest register = new RegisterRequest();
        register.setUsername(TEST_USERNAME);
        register.setPassword("password123");
        authService.register(register);

        LoginRequest login = new LoginRequest();
        login.setUsername(TEST_USERNAME);
        login.setPassword("wrong_password");

        BizException ex = assertThrows(BizException.class, () -> authService.login(login));
        assertEquals(401, ex.getCode());
    }
}
