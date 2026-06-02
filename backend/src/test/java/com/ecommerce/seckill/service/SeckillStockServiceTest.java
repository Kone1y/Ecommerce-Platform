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
        seckillStockService.preloadStock(TEST_SECKILL_PRODUCT_ID, 100, 3600);

        int stock = seckillStockService.getStock(TEST_SECKILL_PRODUCT_ID);
        assertEquals(100, stock);

        long remaining = seckillStockService.decrementStock(TEST_SECKILL_PRODUCT_ID);
        assertEquals(99L, remaining);

        stock = seckillStockService.getStock(TEST_SECKILL_PRODUCT_ID);
        assertEquals(99, stock);
    }

    @Test
    void testRestoreStock() {
        seckillStockService.preloadStock(TEST_SECKILL_PRODUCT_ID, 50, 3600);
        seckillStockService.decrementStock(TEST_SECKILL_PRODUCT_ID);

        seckillStockService.restoreStock(TEST_SECKILL_PRODUCT_ID);

        int stock = seckillStockService.getStock(TEST_SECKILL_PRODUCT_ID);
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
