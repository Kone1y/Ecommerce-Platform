package com.ecommerce.order.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ecommerce.cart.entity.CartItem;
import com.ecommerce.cart.service.CartService;
import com.ecommerce.common.exception.BizException;
import com.ecommerce.common.result.PageResult;
import com.ecommerce.order.dto.CreateOrderRequest;
import com.ecommerce.order.dto.OrderDetailVO;
import com.ecommerce.order.dto.OrderListVO;
import com.ecommerce.order.entity.Order;
import com.ecommerce.order.entity.OrderItem;
import com.ecommerce.order.mapper.OrderItemMapper;
import com.ecommerce.order.mapper.OrderMapper;
import com.ecommerce.notification.event.OrderEventPublisher;
import com.ecommerce.order.util.OrderNoGenerator;
import com.ecommerce.product.entity.Product;
import com.ecommerce.product.entity.ProductSku;
import com.ecommerce.product.service.ProductService;
import com.ecommerce.product.service.ProductSkuService;
import com.ecommerce.seckill.entity.SeckillProduct;
import com.ecommerce.seckill.service.SeckillProductService;
import com.ecommerce.user.entity.UserAddress;
import com.ecommerce.user.service.AddressService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final CartService cartService;
    private final AddressService addressService;
    private final ProductSkuService productSkuService;
    private final ProductService productService;
    private final SeckillProductService seckillProductService;
    private final OrderEventPublisher orderEventPublisher;

    public static final int STATUS_PENDING_PAY = 0;
    public static final int STATUS_PAID = 1;
    public static final int STATUS_PENDING_SHIP = 2;
    public static final int STATUS_SHIPPED = 3;
    public static final int STATUS_COMPLETED = 4;
    public static final int STATUS_CANCELLED = 5;
    public static final int STATUS_REFUNDING = 6;
    public static final int STATUS_REFUNDED = 7;

    private static final Map<Integer, String> STATUS_TEXT_MAP = Map.ofEntries(
            Map.entry(0, "待支付"),
            Map.entry(1, "已支付"),
            Map.entry(2, "待发货"),
            Map.entry(3, "已发货"),
            Map.entry(4, "已完成"),
            Map.entry(5, "已取消"),
            Map.entry(6, "退款中"),
            Map.entry(7, "已退款")
    );

    public static String getStatusText(Integer status) {
        return STATUS_TEXT_MAP.getOrDefault(status, "未知");
    }

    @Transactional(rollbackFor = Exception.class)
    public Order createOrder(Long userId, CreateOrderRequest request) {
        // 1. 查询购物车项
        List<CartItem> cartItems = cartService.listByIds(userId, request.getCartItemIds());
        if (cartItems.isEmpty()) {
            throw new BizException(400, "购物车项不存在");
        }
        for (CartItem item : cartItems) {
            if (!item.getUserId().equals(userId)) {
                throw new BizException(403, "购物车项不属于当前用户");
            }
            if (item.getChecked() == null || item.getChecked() != 1) {
                throw new BizException(400, "购物车项未选中，请先勾选要结算的商品");
            }
        }

        // 2. 校验收货地址
        UserAddress address = addressService.getById(request.getAddressId());
        if (address == null || !address.getUserId().equals(userId)) {
            throw new BizException(400, "收货地址不存在");
        }

        // 3. 校验商品/SKU 状态和库存，计算总金额
        BigDecimal totalAmount = BigDecimal.ZERO;
        List<OrderItem> orderItems = new ArrayList<>();

        for (CartItem cartItem : cartItems) {
            ProductSku sku = productSkuService.getByIdForUpdate(cartItem.getSkuId());
            if (sku == null) {
                throw new BizException(404, "商品SKU不存在: " + cartItem.getSkuId());
            }
            if (sku.getStock() < cartItem.getQuantity()) {
                throw new BizException(400, "商品库存不足: " + sku.getSkuName());
            }

            Product product = productService.getById(cartItem.getProductId());
            if (product == null || product.getStatus() != 1) {
                throw new BizException(400, "商品已下架: " + cartItem.getProductId());
            }

            // 4. 扣减库存（乐观锁）
            int updated = productSkuService.deductStock(cartItem.getSkuId(), cartItem.getQuantity());
            if (updated == 0) {
                throw new BizException(400, "扣减库存失败，请重试: " + sku.getSkuName());
            }

            OrderItem orderItem = new OrderItem();
            orderItem.setProductId(cartItem.getProductId());
            orderItem.setSkuId(cartItem.getSkuId());
            orderItem.setProductName(product.getName());
            orderItem.setProductImage(product.getMainImage());
            orderItem.setSkuName(sku.getSkuName());
            orderItem.setQuantity(cartItem.getQuantity());
            orderItem.setUnitPrice(sku.getPrice());

            BigDecimal itemTotal = sku.getPrice().multiply(BigDecimal.valueOf(cartItem.getQuantity()));
            totalAmount = totalAmount.add(itemTotal);

            orderItems.add(orderItem);
        }

        // 5. 创建订单
        Order order = new Order();
        order.setOrderNo(OrderNoGenerator.generate());
        order.setUserId(userId);
        order.setTotalAmount(totalAmount);
        order.setStatus(STATUS_PENDING_PAY);
        order.setRemark(request.getRemark());
        order.setAddressSnapshot(buildAddressSnapshot(address));

        orderMapper.insert(order);

        // 保存订单项
        for (OrderItem orderItem : orderItems) {
            orderItem.setOrderId(order.getId());
            orderItemMapper.insert(orderItem);
        }

        // 6. 清除已购买的购物车项
        List<Long> purchasedIds = cartItems.stream().map(CartItem::getId).collect(Collectors.toList());
        cartService.removeCheckedItems(userId, purchasedIds);

        // 7. 发布订单创建事件
        orderEventPublisher.publishOrderStatusChanged(
                order.getId(), order.getOrderNo(), userId,
                -1, OrderService.STATUS_PENDING_PAY, order.getTotalAmount()
        );

        return order;
    }

    @Transactional(rollbackFor = Exception.class)
    public void cancelOrder(Long userId, Long orderId) {
        Order order = orderMapper.selectById(orderId);
        if (order == null) {
            throw new BizException(404, "订单不存在");
        }
        if (!order.getUserId().equals(userId)) {
            throw new BizException(403, "无权操作此订单");
        }
        if (order.getStatus() != STATUS_PENDING_PAY) {
            throw new BizException(400, "只有待支付状态的订单才能取消");
        }
        int oldStatus = order.getStatus();

        List<OrderItem> items = orderItemMapper.selectList(
                new LambdaQueryWrapper<OrderItem>().eq(OrderItem::getOrderId, orderId)
        );
        for (OrderItem item : items) {
            productSkuService.addStock(item.getSkuId(), item.getQuantity());
        }

        order.setStatus(STATUS_CANCELLED);
        orderMapper.updateById(order);

        orderEventPublisher.publishOrderStatusChanged(
                orderId, order.getOrderNo(), userId,
                oldStatus, STATUS_CANCELLED, order.getTotalAmount()
        );
    }

    @Transactional(rollbackFor = Exception.class)
    public void shipOrder(Long orderId) {
        Order order = orderMapper.selectById(orderId);
        if (order == null) {
            throw new BizException(404, "订单不存在");
        }
        if (order.getStatus() != STATUS_PAID && order.getStatus() != STATUS_PENDING_SHIP) {
            throw new BizException(400, "只有已支付/待发货状态的订单才能发货");
        }
        int oldStatus = order.getStatus();

        order.setStatus(STATUS_SHIPPED);
        order.setShippingTime(LocalDateTime.now());
        orderMapper.updateById(order);

        orderEventPublisher.publishOrderStatusChanged(
                orderId, order.getOrderNo(), order.getUserId(),
                oldStatus, STATUS_SHIPPED, order.getTotalAmount()
        );
    }

    @Transactional(rollbackFor = Exception.class)
    public void completeOrder(Long userId, Long orderId) {
        Order order = orderMapper.selectById(orderId);
        if (order == null) {
            throw new BizException(404, "订单不存在");
        }
        if (!order.getUserId().equals(userId)) {
            throw new BizException(403, "无权操作此订单");
        }
        if (order.getStatus() != STATUS_SHIPPED) {
            throw new BizException(400, "只有已发货状态的订单才能确认收货");
        }
        int oldStatus = order.getStatus();

        order.setStatus(STATUS_COMPLETED);
        order.setFinishTime(LocalDateTime.now());
        orderMapper.updateById(order);

        orderEventPublisher.publishOrderStatusChanged(
                orderId, order.getOrderNo(), userId,
                oldStatus, STATUS_COMPLETED, order.getTotalAmount()
        );
    }

    public PageResult<OrderListVO> listOrders(Long userId, Integer status, int page, int size) {
        LambdaQueryWrapper<Order> wrapper = new LambdaQueryWrapper<Order>()
                .eq(Order::getUserId, userId);
        if (status != null && status >= 0) {
            wrapper.eq(Order::getStatus, status);
        }
        wrapper.orderByDesc(Order::getCreateTime);

        Page<Order> orderPage = orderMapper.selectPage(new Page<>(page, size), wrapper);

        List<OrderListVO> voList = orderPage.getRecords().stream().map(order -> {
            OrderListVO vo = new OrderListVO();
            vo.setId(order.getId());
            vo.setOrderNo(order.getOrderNo());
            vo.setTotalAmount(order.getTotalAmount());
            vo.setStatus(order.getStatus());
            vo.setStatusText(getStatusText(order.getStatus()));
            vo.setCreateTime(order.getCreateTime());
            return vo;
        }).collect(Collectors.toList());

        return new PageResult<>(
                voList, orderPage.getTotal(), orderPage.getCurrent(), orderPage.getSize()
        );
    }

    public OrderDetailVO getOrderDetail(Long userId, Long orderId) {
        Order order = orderMapper.selectById(orderId);
        if (order == null) {
            throw new BizException(404, "订单不存在");
        }
        if (!order.getUserId().equals(userId)) {
            throw new BizException(403, "无权查看此订单");
        }

        List<OrderItem> items = orderItemMapper.selectList(
                new LambdaQueryWrapper<OrderItem>().eq(OrderItem::getOrderId, orderId)
        );

        OrderDetailVO vo = new OrderDetailVO();
        vo.setId(order.getId());
        vo.setOrderNo(order.getOrderNo());
        vo.setTotalAmount(order.getTotalAmount());
        vo.setStatus(order.getStatus());
        vo.setStatusText(getStatusText(order.getStatus()));
        vo.setPayMethod(order.getPayMethod());
        vo.setPayTime(order.getPayTime());
        vo.setShippingTime(order.getShippingTime());
        vo.setFinishTime(order.getFinishTime());
        vo.setAddressSnapshot(order.getAddressSnapshot());
        vo.setRemark(order.getRemark());
        vo.setCreateTime(order.getCreateTime());

        List<OrderDetailVO.OrderItemVO> itemVOs = items.stream().map(item -> {
            OrderDetailVO.OrderItemVO itemVO = new OrderDetailVO.OrderItemVO();
            itemVO.setId(item.getId());
            itemVO.setProductId(item.getProductId());
            itemVO.setSkuId(item.getSkuId());
            itemVO.setProductName(item.getProductName());
            itemVO.setProductImage(item.getProductImage());
            itemVO.setSkuName(item.getSkuName());
            itemVO.setQuantity(item.getQuantity());
            itemVO.setUnitPrice(item.getUnitPrice());
            itemVO.setTotalPrice(item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity())));
            return itemVO;
        }).collect(Collectors.toList());

        vo.setOrderItems(itemVOs);

        return vo;
    }

    public Order getOrderById(Long orderId) {
        return orderMapper.selectById(orderId);
    }

    public void updateOrderStatus(Long orderId, Integer status) {
        orderMapper.update(null,
                new LambdaUpdateWrapper<Order>()
                        .eq(Order::getId, orderId)
                        .set(Order::getStatus, status)
        );
    }

    public Order getByOrderNo(String orderNo) {
        return orderMapper.selectOne(
                new LambdaQueryWrapper<Order>().eq(Order::getOrderNo, orderNo)
        );
    }

    @Transactional(rollbackFor = Exception.class)
    public Long createSeckillOrder(Long userId, Long seckillProductId, Long skuId) {
        SeckillProduct seckillProduct = seckillProductService.getById(seckillProductId);

        ProductSku sku = productSkuService.getByIdForUpdate(skuId);
        if (sku == null) {
            throw new BizException(404, "SKU不存在");
        }

        Product product = productService.getById(seckillProduct.getProductId());
        if (product == null) {
            throw new BizException(404, "商品不存在");
        }

        UserAddress address = addressService.getDefaultAddress(userId);
        if (address == null) {
            throw new BizException(400, "请先设置收货地址");
        }

        Order order = new Order();
        order.setOrderNo(OrderNoGenerator.generate());
        order.setUserId(userId);
        order.setTotalAmount(seckillProduct.getSeckillPrice());
        order.setStatus(STATUS_PENDING_PAY);
        order.setAddressSnapshot(buildAddressSnapshot(address));

        orderMapper.insert(order);

        OrderItem orderItem = new OrderItem();
        orderItem.setOrderId(order.getId());
        orderItem.setProductId(product.getId());
        orderItem.setSkuId(skuId);
        orderItem.setProductName(product.getName());
        orderItem.setProductImage(product.getMainImage());
        orderItem.setSkuName(sku.getSkuName());
        orderItem.setQuantity(1);
        orderItem.setUnitPrice(seckillProduct.getSeckillPrice());
        orderItemMapper.insert(orderItem);

        int updated = productSkuService.deductStock(skuId, 1);
        if (updated == 0) {
            throw new BizException(400, "SKU库存扣减失败");
        }

        seckillProductService.decrementAvailableStock(seckillProductId);

        log.info("秒杀订单创建成功: orderId={}, userId={}, seckillProductId={}, skuId={}",
                order.getId(), userId, seckillProductId, skuId);

        return order.getId();
    }

    private Map<String, String> buildAddressSnapshot(UserAddress address) {
        return Map.of(
                "receiverName", address.getReceiverName(),
                "phone", address.getPhone(),
                "province", address.getProvince(),
                "city", address.getCity(),
                "district", address.getDistrict(),
                "detail", address.getDetail()
        );
    }
}
