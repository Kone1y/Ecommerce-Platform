package com.ecommerce.seckill.consumer;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ecommerce.common.config.RabbitMQConfig;
import com.ecommerce.seckill.dto.SeckillOrderDTO;
import com.ecommerce.seckill.entity.SeckillOrder;
import com.ecommerce.seckill.mapper.SeckillOrderMapper;
import com.ecommerce.seckill.service.SeckillProductService;
import com.ecommerce.seckill.service.SeckillStockService;
import com.ecommerce.order.service.OrderService;
import com.ecommerce.product.service.ProductSkuService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Component
@RequiredArgsConstructor
public class SeckillOrderConsumer {

    private final SeckillOrderMapper seckillOrderMapper;
    private final SeckillProductService seckillProductService;
    private final SeckillStockService seckillStockService;
    private final OrderService orderService;
    private final ProductSkuService productSkuService;

    @RabbitListener(queues = RabbitMQConfig.SECKILL_ORDER_QUEUE)
    public void onSeckillOrderMessage(SeckillOrderDTO dto,
                                       @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag,
                                       com.rabbitmq.client.Channel channel) {
        log.info("收到秒杀订单消息: messageId={}, userId={}, seckillProductId={}",
                dto.getMessageId(), dto.getUserId(), dto.getSeckillProductId());

        SeckillOrder seckillOrder = null;
        try {
            // 1. 幂等性校验 + 创建/获取秒杀订单记录
            seckillOrder = findOrCreateSeckillOrder(dto);

            if (seckillOrder.getStatus() == 1) {
                log.info("秒杀订单已处理（幂等）: userId={}, seckillProductId={}, orderId={}",
                        dto.getUserId(), dto.getSeckillProductId(), seckillOrder.getOrderId());
                channel.basicAck(deliveryTag, false);
                return;
            }

            // 2. 调用 OrderService 创建实际订单
            Long orderId = orderService.createSeckillOrder(
                    dto.getUserId(),
                    dto.getSeckillProductId(),
                    dto.getSkuId()
            );

            // 3. 更新秒杀订单状态为成功
            seckillOrder.setStatus(1);
            seckillOrder.setOrderId(orderId);
            seckillOrderMapper.updateById(seckillOrder);

            log.info("秒杀订单创建成功: messageId={}, orderId={}, userId={}, seckillProductId={}",
                    dto.getMessageId(), orderId, dto.getUserId(), dto.getSeckillProductId());

            channel.basicAck(deliveryTag, false);

        } catch (Exception e) {
            log.error("秒杀订单处理失败: messageId={}, userId={}, seckillProductId={}",
                    dto.getMessageId(), dto.getUserId(), dto.getSeckillProductId(), e);

            try {
                if (seckillOrder != null && seckillOrder.getStatus() == 0) {
                    seckillOrder.setStatus(2);
                    seckillOrderMapper.updateById(seckillOrder);
                }

                seckillStockService.restoreStock(dto.getSeckillProductId());
                seckillProductService.incrementAvailableStock(dto.getSeckillProductId());
                productSkuService.addStock(dto.getSkuId(), 1);
                log.info("已恢复库存: seckillProductId={}, skuId={}", dto.getSeckillProductId(), dto.getSkuId());

                seckillStockService.removeUserOrdered(dto.getUserId(), dto.getSeckillProductId());
            } catch (Exception ex) {
                log.error("恢复库存失败: seckillProductId={}", dto.getSeckillProductId(), ex);
            }

            try {
                channel.basicNack(deliveryTag, false, false);
            } catch (Exception ex) {
                log.error("消息拒绝失败", ex);
            }
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public SeckillOrder findOrCreateSeckillOrder(SeckillOrderDTO dto) {
        SeckillOrder existing = seckillOrderMapper.selectOne(
                new LambdaQueryWrapper<SeckillOrder>()
                        .eq(SeckillOrder::getUserId, dto.getUserId())
                        .eq(SeckillOrder::getSeckillProductId, dto.getSeckillProductId())
        );
        if (existing != null) {
            return existing;
        }
        SeckillOrder seckillOrder = new SeckillOrder();
        seckillOrder.setUserId(dto.getUserId());
        seckillOrder.setSeckillProductId(dto.getSeckillProductId());
        seckillOrder.setStatus(0);
        seckillOrderMapper.insert(seckillOrder);
        return seckillOrder;
    }
}
