package com.ecommerce.order.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ecommerce.common.exception.BizException;
import com.ecommerce.notification.event.OrderEventPublisher;
import com.ecommerce.order.entity.Order;
import com.ecommerce.order.entity.PaymentRecord;
import com.ecommerce.order.mapper.PaymentRecordMapper;
import com.ecommerce.order.util.OrderNoGenerator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentService {

    private final PaymentRecordMapper paymentRecordMapper;
    private final OrderService orderService;
    private final OrderEventPublisher orderEventPublisher;

    @Transactional(rollbackFor = Exception.class)
    public PaymentRecord createPayment(Long userId, Long orderId, String paymentMethod) {
        Order order = orderService.getOrderById(orderId);
        if (order == null) {
            throw new BizException(404, "订单不存在");
        }
        if (!order.getUserId().equals(userId)) {
            throw new BizException(403, "无权操作此订单");
        }
        if (order.getStatus() != OrderService.STATUS_PENDING_PAY) {
            throw new BizException(400, "订单状态不正确，无法支付");
        }

        PaymentRecord existing = paymentRecordMapper.selectOne(
                new LambdaQueryWrapper<PaymentRecord>()
                        .eq(PaymentRecord::getOrderId, orderId)
                        .eq(PaymentRecord::getStatus, 0)
        );
        if (existing != null) {
            return existing;
        }

        PaymentRecord paymentRecord = new PaymentRecord();
        paymentRecord.setOrderId(orderId);
        paymentRecord.setPaymentNo(OrderNoGenerator.generate());
        paymentRecord.setPaymentMethod(paymentMethod);
        paymentRecord.setAmount(order.getTotalAmount());
        paymentRecord.setStatus(0);

        paymentRecordMapper.insert(paymentRecord);

        return paymentRecord;
    }

    @Transactional(rollbackFor = Exception.class)
    public void mockPayCallback(String paymentNo) {
        PaymentRecord paymentRecord = paymentRecordMapper.selectOne(
                new LambdaQueryWrapper<PaymentRecord>()
                        .eq(PaymentRecord::getPaymentNo, paymentNo)
        );
        if (paymentRecord == null) {
            throw new BizException(404, "支付记录不存在");
        }

        if (paymentRecord.getStatus() == 1) {
            log.info("支付回调幂等处理: paymentNo={} 已是成功状态，跳过", paymentNo);
            return;
        }

        if (paymentRecord.getStatus() != 0) {
            throw new BizException(400, "支付记录状态异常，无法回调");
        }

        paymentRecord.setStatus(1);
        paymentRecord.setPayTime(LocalDateTime.now());
        paymentRecord.setCallbackData(Map.of(
                "paymentNo", paymentNo,
                "status", "SUCCESS",
                "mockTime", LocalDateTime.now().toString()
        ));
        paymentRecordMapper.updateById(paymentRecord);

        Order order = orderService.getOrderById(paymentRecord.getOrderId());
        if (order != null && order.getStatus() == OrderService.STATUS_PENDING_PAY) {
            int oldStatus = order.getStatus();
            order.setStatus(OrderService.STATUS_PAID);
            order.setPayMethod(paymentRecord.getPaymentMethod());
            order.setPayTime(LocalDateTime.now());
            orderService.updateOrderStatus(order.getId(), OrderService.STATUS_PAID);

            orderEventPublisher.publishOrderStatusChanged(
                    order.getId(), order.getOrderNo(), order.getUserId(),
                    oldStatus, OrderService.STATUS_PAID, order.getTotalAmount()
            );
        }
    }
}
