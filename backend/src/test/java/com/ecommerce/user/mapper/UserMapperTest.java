package com.ecommerce.user.mapper;

import com.ecommerce.user.entity.User;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class UserMapperTest {

    @Autowired
    private UserMapper userMapper;

    @Test
    void testInsertAndSelect() {
        User user = new User();
        user.setUsername("testuser_" + System.currentTimeMillis());
        user.setPasswordHash("$2a$10$dummyhash");
        user.setEmail("test@example.com");
        user.setNickname("Test");
        user.setStatus(1);
        user.setRole("USER");

        int rows = userMapper.insert(user);
        assertEquals(1, rows);
        assertNotNull(user.getId());

        User found = userMapper.selectById(user.getId());
        assertEquals(user.getUsername(), found.getUsername());
        assertEquals("Test", found.getNickname());

        userMapper.deleteById(user.getId());
    }
}
