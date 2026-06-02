package com.ecommerce.integration;

import com.ecommerce.auth.dto.LoginRequest;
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

import static org.hamcrest.Matchers.containsString;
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
        int stock = seckillStockService.getStock(seckillProductId);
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

        // 第二次秒杀应失败 (BizException -> Result.error(400, "您已经参与过此次秒杀"))
        mockMvc.perform(post("/api/seckill/" + seckillProductId)
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.message").value(containsString("已经参与")));
    }

    @Test
    @DisplayName("库存耗尽: 超过库存的请求应被拒绝")
    void testStockExhausted() throws Exception {
        // 直接将 Redis 库存设置为 0（避免通过 doSeckill 调用导致 MQ 消费者回滚库存）
        stringRedisTemplate.opsForValue().set(STOCK_KEY_PREFIX + seckillProductId, "0");

        // 再次秒杀应返回库存不足
        mockMvc.perform(post("/api/seckill/" + seckillProductId)
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.message").value(containsString("抢光")));
    }

    @Test
    @DisplayName("查询秒杀结果")
    void testQuerySeckillResult() throws Exception {
        // 先执行秒杀
        mockMvc.perform(post("/api/seckill/" + seckillProductId)
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk());

        // 等待 MQ 消费者处理消息（创建 SeckillOrder 记录）
        Thread.sleep(3000);

        // 查询秒杀结果
        mockMvc.perform(get("/api/seckill/result/" + seckillProductId)
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data").exists())
                .andExpect(jsonPath("$.data.seckillOrderId").exists());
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

        // 核心不变量：成功数不超过库存（Lua 脚本保证原子性，不超卖）
        assertTrue(successCount.get() <= stock,
                "成功秒杀数不应超过库存数，实际: " + successCount.get() + " > " + stock);
        assertEquals(threadCount, successCount.get() + failCount.get(),
                "所有线程应完成（成功+失败=总线程数）");

        // Redis 库存不应为负（消费者可能异步恢复部分库存）
        int remainingStock = seckillStockService.getStock(seckillProductId);
        assertTrue(remainingStock >= 0, "Redis 库存不应为负数");

        // 清理 ordered keys
        for (int i = 0; i < threadCount; i++) {
            stringRedisTemplate.delete(ORDERED_KEY_PREFIX + (80000L + i) + ":" + seckillProductId);
        }
    }
}
