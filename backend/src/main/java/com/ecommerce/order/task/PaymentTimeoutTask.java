package com.ecommerce.order.task;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ecommerce.notification.service.NotificationService;
import com.ecommerce.notification.util.NotificationHelper;
import com.ecommerce.order.entity.Order;
import com.ecommerce.order.entity.OrderItem;
import com.ecommerce.order.mapper.OrderItemMapper;
import com.ecommerce.order.mapper.OrderMapper;
import com.ecommerce.product.service.ProductSkuService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentTimeoutTask {

    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final ProductSkuService productSkuService;
    private final NotificationService notificationService;

    private static final int PAYMENT_TIMEOUT_MINUTES = 15;

    @Scheduled(fixedDelay = 60_000)
    @Transactional(rollbackFor = Exception.class)
    public void cancelTimeoutOrders() {
        LocalDateTime threshold = LocalDateTime.now().minusMinutes(PAYMENT_TIMEOUT_MINUTES);

        List<Order> timeoutOrders = orderMapper.selectList(
                new LambdaQueryWrapper<Order>()
                        .eq(Order::getStatus, 0)
                        .lt(Order::getCreateTime, threshold)
                        .last("LIMIT 100")
        );

        if (timeoutOrders.isEmpty()) {
            return;
        }

        log.info("开始处理超时未支付订单: count={}", timeoutOrders.size());

        for (Order order : timeoutOrders) {
            try {
                cancelOrderAndRestoreStock(order);
                log.info("超时订单已自动取消: orderId={}, orderNo={}", order.getId(), order.getOrderNo());
            } catch (Exception e) {
                log.error("超时订单自动取消失败: orderId={}, error={}", order.getId(), e.getMessage(), e);
            }
        }
    }

    private void cancelOrderAndRestoreStock(Order order) {
        List<OrderItem> items = orderItemMapper.selectList(
                new LambdaQueryWrapper<OrderItem>().eq(OrderItem::getOrderId, order.getId())
        );
        for (OrderItem item : items) {
            productSkuService.addStock(item.getSkuId(), item.getQuantity());
        }

        order.setStatus(5);
        orderMapper.updateById(order);

        String title = "订单超时自动取消";
        String content = NotificationHelper.getPaymentTimeoutContent(order.getOrderNo());
        notificationService.send(order.getUserId(), title, content, "ORDER");
    }
}
