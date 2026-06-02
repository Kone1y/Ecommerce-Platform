package com.ecommerce.seckill.service;

import com.ecommerce.common.exception.BizException;
import com.ecommerce.seckill.entity.SeckillOrder;
import com.ecommerce.seckill.entity.SeckillProduct;
import com.ecommerce.seckill.mapper.SeckillOrderMapper;
import com.ecommerce.seckill.mapper.SeckillProductMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.math.BigDecimal;
import java.time.LocalDateTime;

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

        seckillService.preloadSeckillProduct(product);
    }

    @AfterEach
    void cleanup() {
        stringRedisTemplate.delete("seckill:stock:" + seckillProductId);
        stringRedisTemplate.delete("seckill:ordered:" + TEST_USER_1 + ":" + seckillProductId);
        stringRedisTemplate.delete("seckill:ordered:" + TEST_USER_2 + ":" + seckillProductId);

        if (seckillProductId != null) {
            seckillProductMapper.deleteById(seckillProductId);
            seckillOrderMapper.delete(
                    new LambdaQueryWrapper<SeckillOrder>()
                            .eq(SeckillOrder::getSeckillProductId, seckillProductId)
            );
        }
    }

    @Test
    void testDoSeckillSuccess() {
        String result = seckillService.doSeckill(TEST_USER_1, seckillProductId);
        assertNotNull(result);
        assertTrue(result.contains("排队中"));

        int stock = seckillStockService.getStock(seckillProductId);
        assertEquals(9, stock);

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
        seckillService.doSeckill(TEST_USER_1, seckillProductId);
        stringRedisTemplate.opsForValue().set("seckill:stock:" + seckillProductId, "0");

        BizException ex = assertThrows(BizException.class,
                () -> seckillService.doSeckill(TEST_USER_2, seckillProductId));
        assertEquals(400, ex.getCode());
        assertTrue(ex.getMessage().contains("抢光"));
    }

    @Test
    void testDoSeckillNotStarted() {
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
