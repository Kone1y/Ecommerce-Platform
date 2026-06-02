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
import java.util.List;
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

    private static final String STOCK_KEY_PREFIX = "seckill:stock:";
    private static final String ORDERED_KEY_PREFIX = "seckill:ordered:";

    private static final long LUA_SUCCESS = 0L;
    private static final long LUA_STOCK_EMPTY = 1L;
    private static final long LUA_DUPLICATE_ORDER = 2L;

    private final Map<Long, com.google.common.util.concurrent.RateLimiter> rateLimiters = new ConcurrentHashMap<>();
    private static final double DEFAULT_PERMITS_PER_SECOND = 500.0;

    private DefaultRedisScript<Long> seckillScript;

    @PostConstruct
    public void init() {
        seckillScript = new DefaultRedisScript<>();
        seckillScript.setResultType(Long.class);
        seckillScript.setScriptSource(new ResourceScriptSource(new ClassPathResource("lua/seckill.lua")));
        log.info("秒杀Lua脚本加载完成");
    }

    public String doSeckill(Long userId, Long seckillProductId) {
        SeckillProduct seckillProduct = seckillProductService.getById(seckillProductId);

        LocalDateTime now = LocalDateTime.now();
        if (now.isBefore(seckillProduct.getStartTime())) {
            throw new BizException(400, "秒杀尚未开始");
        }
        if (now.isAfter(seckillProduct.getEndTime())) {
            throw new BizException(400, "秒杀已结束");
        }
        if (seckillProduct.getStatus() != 1) {
            throw new BizException(400, "秒杀活动未在进行中");
        }

        com.google.common.util.concurrent.RateLimiter rateLimiter = rateLimiters.computeIfAbsent(
                seckillProductId, k -> com.google.common.util.concurrent.RateLimiter.create(DEFAULT_PERMITS_PER_SECOND)
        );
        if (!rateLimiter.tryAcquire()) {
            throw new BizException(429, "服务器繁忙，请稍后再试");
        }

        String stockKey = STOCK_KEY_PREFIX + seckillProductId;
        String orderedKey = ORDERED_KEY_PREFIX + userId + ":" + seckillProductId;

        Long result = stringRedisTemplate.execute(
                seckillScript,
                List.of(stockKey, orderedKey),
                userId.toString()
        );

        if (result == null) {
            log.error("秒杀Lua脚本执行返回null: userId={}, seckillProductId={}", userId, seckillProductId);
            throw new BizException(500, "系统异常，请稍后再试");
        }

        switch (result.intValue()) {
            case (int) LUA_SUCCESS:
                try {
                    sendSeckillOrderMessage(userId, seckillProductId, seckillProduct.getSkuId());
                    log.info("秒杀成功: userId={}, seckillProductId={}", userId, seckillProductId);
                } catch (Exception e) {
                    log.error("MQ发送失败，回滚Redis库存: userId={}, seckillProductId={}", userId, seckillProductId, e);
                    stringRedisTemplate.opsForValue().increment(stockKey);
                    stringRedisTemplate.delete(orderedKey);
                    throw new BizException(500, "系统繁忙，请稍后再试");
                }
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

    public void preloadSeckillProduct(SeckillProduct product) {
        long expireSeconds = java.time.Duration.between(
                LocalDateTime.now(),
                product.getEndTime()
        ).getSeconds() + 3600;

        String stockKey = STOCK_KEY_PREFIX + product.getId();
        stringRedisTemplate.opsForValue().set(
                stockKey,
                product.getAvailableStock().toString(),
                expireSeconds,
                TimeUnit.SECONDS
        );

        rateLimiters.put(product.getId(),
                com.google.common.util.concurrent.RateLimiter.create(DEFAULT_PERMITS_PER_SECOND));

        log.info("预热秒杀商品: id={}, stock={}, expireSeconds={}",
                product.getId(), product.getAvailableStock(), expireSeconds);
    }
}
