package com.ecommerce.seckill.consumer;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ecommerce.common.config.RabbitMQConfig;
import com.ecommerce.seckill.dto.SeckillOrderDTO;
import com.ecommerce.seckill.entity.SeckillOrder;
import com.ecommerce.seckill.mapper.SeckillOrderMapper;
import com.ecommerce.seckill.service.SeckillProductService;
import com.ecommerce.seckill.service.SeckillStockService;
import com.ecommerce.order.service.OrderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class SeckillOrderConsumer {

    private final SeckillOrderMapper seckillOrderMapper;
    private final SeckillProductService seckillProductService;
    private final SeckillStockService seckillStockService;
    private final OrderService orderService;

    @RabbitListener(queues = RabbitMQConfig.SECKILL_ORDER_QUEUE)
    public void onSeckillOrderMessage(SeckillOrderDTO dto,
                                       @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag,
                                       com.rabbitmq.client.Channel channel) {
        log.info("收到秒杀订单消息: messageId={}, userId={}, seckillProductId={}",
                dto.getMessageId(), dto.getUserId(), dto.getSeckillProductId());

        try {
            // 1. 幂等性校验
            SeckillOrder existingOrder = seckillOrderMapper.selectOne(
                    new LambdaQueryWrapper<SeckillOrder>()
                            .eq(SeckillOrder::getUserId, dto.getUserId())
                            .eq(SeckillOrder::getSeckillProductId, dto.getSeckillProductId())
            );

            if (existingOrder != null && existingOrder.getStatus() == 1) {
                log.info("秒杀订单已处理（幂等）: userId={}, seckillProductId={}, orderId={}",
                        dto.getUserId(), dto.getSeckillProductId(), existingOrder.getOrderId());
                channel.basicAck(deliveryTag, false);
                return;
            }

            // 2. 创建秒杀订单记录（状态=0 排队中）
            if (existingOrder == null) {
                SeckillOrder seckillOrder = new SeckillOrder();
                seckillOrder.setUserId(dto.getUserId());
                seckillOrder.setSeckillProductId(dto.getSeckillProductId());
                seckillOrder.setStatus(0);
                seckillOrderMapper.insert(seckillOrder);
            }

            // 3. 调用 OrderService 创建实际订单
            Long orderId = orderService.createSeckillOrder(
                    dto.getUserId(),
                    dto.getSeckillProductId(),
                    dto.getSkuId()
            );

            // 4. 更新秒杀订单状态为成功
            SeckillOrder updateOrder = seckillOrderMapper.selectOne(
                    new LambdaQueryWrapper<SeckillOrder>()
                            .eq(SeckillOrder::getUserId, dto.getUserId())
                            .eq(SeckillOrder::getSeckillProductId, dto.getSeckillProductId())
            );
            if (updateOrder != null) {
                updateOrder.setStatus(1);
                updateOrder.setOrderId(orderId);
                seckillOrderMapper.updateById(updateOrder);
            }

            log.info("秒杀订单创建成功: messageId={}, orderId={}, userId={}, seckillProductId={}",
                    dto.getMessageId(), orderId, dto.getUserId(), dto.getSeckillProductId());

            channel.basicAck(deliveryTag, false);

        } catch (Exception e) {
            log.error("秒杀订单处理失败: messageId={}, userId={}, seckillProductId={}",
                    dto.getMessageId(), dto.getUserId(), dto.getSeckillProductId(), e);

            try {
                SeckillOrder failedOrder = seckillOrderMapper.selectOne(
                        new LambdaQueryWrapper<SeckillOrder>()
                                .eq(SeckillOrder::getUserId, dto.getUserId())
                                .eq(SeckillOrder::getSeckillProductId, dto.getSeckillProductId())
                );
                if (failedOrder != null && failedOrder.getStatus() == 0) {
                    failedOrder.setStatus(2);
                    seckillOrderMapper.updateById(failedOrder);
                }

                seckillStockService.restoreStock(dto.getSeckillProductId());
                seckillProductService.incrementAvailableStock(dto.getSeckillProductId());
                log.info("已恢复库存: seckillProductId={}", dto.getSeckillProductId());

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
}
