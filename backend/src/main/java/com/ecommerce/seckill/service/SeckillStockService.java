package com.ecommerce.seckill.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ecommerce.seckill.entity.SeckillProduct;
import com.ecommerce.seckill.mapper.SeckillProductMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class SeckillStockService {

    private final SeckillProductMapper seckillProductMapper;
    private final StringRedisTemplate stringRedisTemplate;

    private static final String STOCK_KEY_PREFIX = "seckill:stock:";

    /**
     * Preload all active seckill product stock into Redis.
     * Call this before a seckill event starts.
     */
    public void preloadStock() {
        List<SeckillProduct> activeList = seckillProductMapper.selectList(
                new LambdaQueryWrapper<SeckillProduct>()
                        .eq(SeckillProduct::getStatus, 1)
        );
        for (SeckillProduct sp : activeList) {
            String key = STOCK_KEY_PREFIX + sp.getId();
            stringRedisTemplate.opsForValue().set(key, String.valueOf(sp.getAvailableStock()));
            log.info("Preloaded seckill stock: productId={}, stock={}", sp.getId(), sp.getAvailableStock());
        }
        log.info("Preloaded {} seckill products stock into Redis", activeList.size());
    }

    /**
     * Get remaining stock for a seckill product from Redis.
     */
    public int getStock(Long seckillProductId) {
        String key = STOCK_KEY_PREFIX + seckillProductId;
        String value = stringRedisTemplate.opsForValue().get(key);
        if (value == null) {
            return -1; // not preloaded
        }
        return Integer.parseInt(value);
    }

    /**
     * Decrease stock atomically in Redis. Returns new stock value after decrement.
     * Returns -1 if stock was already depleted.
     */
    public long decrementStock(Long seckillProductId) {
        String key = STOCK_KEY_PREFIX + seckillProductId;
        Long remaining = stringRedisTemplate.opsForValue().decrement(key);
        if (remaining == null || remaining < 0) {
            // Stock exhausted, restore to 0 to prevent negative values
            if (remaining != null) {
                stringRedisTemplate.opsForValue().increment(key);
            }
            return -1;
        }
        return remaining;
    }

    /**
     * Revert a stock decrement (e.g., when order creation fails).
     */
    public void incrementStock(Long seckillProductId) {
        String key = STOCK_KEY_PREFIX + seckillProductId;
        stringRedisTemplate.opsForValue().increment(key);
    }

    /**
     * Restore stock in Redis (alias for incrementStock, used in consumer error handling).
     */
    public void restoreStock(Long seckillProductId) {
        incrementStock(seckillProductId);
    }

    /**
     * Preload stock for a single seckill product with TTL.
     */
    public void preloadStock(Long seckillProductId, int stock, long expireSeconds) {
        String key = STOCK_KEY_PREFIX + seckillProductId;
        stringRedisTemplate.opsForValue().set(key, String.valueOf(stock), expireSeconds, TimeUnit.SECONDS);
        log.info("Preloaded seckill stock: productId={}, stock={}, expireSeconds={}", seckillProductId, stock, expireSeconds);
    }

    /**
     * Mark that a user has ordered a seckill product (idempotent).
     * Returns true if this is the first time, false if already marked.
     */
    public boolean markUserOrdered(Long userId, Long seckillProductId) {
        String key = "seckill:ordered:" + userId + ":" + seckillProductId;
        Boolean result = stringRedisTemplate.opsForValue().setIfAbsent(key, "1");
        return Boolean.TRUE.equals(result);
    }

    /**
     * Check if a user has already ordered a seckill product.
     */
    public boolean hasUserOrdered(Long userId, Long seckillProductId) {
        String key = "seckill:ordered:" + userId + ":" + seckillProductId;
        Boolean exists = stringRedisTemplate.hasKey(key);
        return Boolean.TRUE.equals(exists);
    }

    /**
     * Remove the user-ordered flag from Redis so the user can retry.
     */
    public void removeUserOrdered(Long userId, Long seckillProductId) {
        String key = "seckill:ordered:" + userId + ":" + seckillProductId;
        stringRedisTemplate.delete(key);
    }
}
