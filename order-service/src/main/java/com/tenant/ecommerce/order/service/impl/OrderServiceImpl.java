package com.tenant.ecommerce.order.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.tenant.ecommerce.common.api.PageRequest;
import com.tenant.ecommerce.common.api.PageResponse;
import com.tenant.ecommerce.common.api.ResultCode;
import com.tenant.ecommerce.common.constant.OrderStatus;
import com.tenant.ecommerce.common.exception.BusinessException;
import com.tenant.ecommerce.common.exception.LockAcquisitionException;
import com.tenant.dynamic.ds.core.context.TenantContext;
import com.tenant.ecommerce.common.tenant.TenantKeyHelper;
import com.tenant.ecommerce.common.tenant.UserContext;
import com.tenant.ecommerce.order.dto.OrderCreateRequest;
import com.tenant.ecommerce.order.dto.OrderCreateRequest.OrderItemDTO;
import com.tenant.ecommerce.order.dto.OrderPageRequest;
import com.tenant.ecommerce.order.dto.OrderStatusUpdateRequest;
import com.tenant.ecommerce.order.dto.OrderVO;
import com.tenant.ecommerce.order.dto.OrderVO.OrderItemVO;
import com.tenant.ecommerce.order.entity.Order;
import com.tenant.ecommerce.order.entity.OrderItem;
import com.tenant.ecommerce.order.limit.OrderRateLimiter;
import com.tenant.ecommerce.order.mapper.OrderItemMapper;
import com.tenant.ecommerce.order.mapper.OrderMapper;
import com.tenant.ecommerce.order.mq.OrderEventPublisher;
import com.tenant.ecommerce.order.service.OrderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderServiceImpl implements OrderService {

    private static final String HOT_ORDERS_PREFIX = "orders:hot";
    private static final long HOT_ORDERS_TTL_DAYS = 30;
    private static final long ORDER_CACHE_TTL_MINUTES = 10;

    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final RedissonClient redissonClient;
    private final RedisTemplate<String, Object> redisTemplate;
    private final OrderRateLimiter orderRateLimiter;
    private final OrderEventPublisher orderEventPublisher;

    @Value("${order.payment-timeout-minutes:30}")
    private int paymentTimeoutMinutes;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public OrderVO createOrder(OrderCreateRequest request) {
        Long userId = getCurrentUserId();
        if (request.getUserId() == null) {
            request.setUserId(userId);
        }

        String lockKey = TenantKeyHelper.buildLockKey("order:create:" + userId);
        RLock lock = redissonClient.getLock(lockKey);

        try {
            // 1. Acquire distributed lock to prevent duplicate orders
            if (!lock.tryLock(3, 10, TimeUnit.SECONDS)) {
                throw new LockAcquisitionException("Please try again later");
            }

            // 2. Rate limiting check
            orderRateLimiter.checkUserRate(userId.toString());
            orderRateLimiter.checkGlobalRate();

            // 3. Per-product rate check for each item (prevent rapid repeat purchase of same product)
            for (OrderItemDTO itemDTO : request.getItems()) {
                orderRateLimiter.checkProductRate(userId.toString(), itemDTO.getProductId());
            }

            // 4. Validate request
            if (request.getItems() == null || request.getItems().isEmpty()) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "Order must contain at least one item");
            }

            // 4. Generate order number
            String orderNo = generateOrderNo();

            // 5. Calculate total from items
            BigDecimal total = calculateTotal(request.getItems());

            // 6. Create order in DB
            LocalDateTime now = LocalDateTime.now();
            Order order = new Order();
            order.setOrderNo(orderNo);
            order.setUserId(userId);
            order.setTenantId(TenantContext.getTenantId());
            order.setTotalAmount(total);
            order.setCreateTime(now);
            order.setUpdateTime(now);
            order.setStatus(OrderStatus.PENDING_PAYMENT.getCode());
            order.setReceiverName(request.getReceiverName());
            order.setReceiverPhone(request.getReceiverPhone());
            order.setReceiverAddress(request.getReceiverAddress());
            order.setRemark(request.getRemark());
            orderMapper.insert(order);

            // 7. Insert order items
            for (OrderItemDTO itemDTO : request.getItems()) {
                OrderItem orderItem = new OrderItem();
                orderItem.setOrderId(order.getId());
                orderItem.setProductId(itemDTO.getProductId());
                orderItem.setProductName(itemDTO.getProductName());
                orderItem.setProductImage(itemDTO.getProductImage());
                orderItem.setPrice(itemDTO.getPrice());
                orderItem.setQuantity(itemDTO.getQuantity());
                orderItem.setSubtotal(itemDTO.getPrice().multiply(BigDecimal.valueOf(itemDTO.getQuantity())));
                orderItemMapper.insert(orderItem);
            }

            // 8. Lock stock (update inventory in same DB)
            // For MVP we do a direct DB update; in production this would call product-service via Feign
            for (OrderItemDTO itemDTO : request.getItems()) {
                lockStock(itemDTO.getProductId(), itemDTO.getQuantity());
            }

            // 9. Add to Redis hot-data ZSet
            String hotKey = TenantKeyHelper.buildRedisKey(HOT_ORDERS_PREFIX, userId.toString());
            redisTemplate.opsForZSet().add(hotKey, orderNo, System.currentTimeMillis());
            redisTemplate.expire(hotKey, HOT_ORDERS_TTL_DAYS, TimeUnit.DAYS);

            // 10. Publish order created event (RabbitMQ) - best effort
            orderEventPublisher.publishOrderCreated(order);

            // 11. Send delay message for auto-cancel (if not paid within timeout)
            orderEventPublisher.publishOrderDelayCheck(order, paymentTimeoutMinutes);

            log.info("Order created successfully: orderNo={}, userId={}, total={}", orderNo, userId, total);
            return convertToVO(order);

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BusinessException("Order creation interrupted");
        } finally {
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    @Override
    public OrderVO getOrderById(Long id) {
        Order order = orderMapper.selectById(id);
        if (order == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "Order not found: " + id);
        }
        return convertToVO(order);
    }

    @Override
    public Order getOrderByOrderNo(String orderNo) {
        Order order = orderMapper.findByOrderNo(orderNo);
        if (order == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "Order not found: " + orderNo);
        }
        return order;
    }

    @Override
    public PageResponse<OrderVO> getUserOrders(OrderPageRequest request) {
        LambdaQueryWrapper<Order> wrapper = new LambdaQueryWrapper<>();

        if (request.getUserId() != null) {
            wrapper.eq(Order::getUserId, request.getUserId());
        }
        if (request.getStatus() != null) {
            wrapper.eq(Order::getStatus, request.getStatus());
        }
        if (request.getStartDate() != null) {
            wrapper.ge(Order::getCreateTime, request.getStartDate());
        }
        if (request.getEndDate() != null) {
            wrapper.le(Order::getCreateTime, request.getEndDate());
        }

        wrapper.orderByDesc(Order::getCreateTime);

        IPage<Order> page = orderMapper.selectPage(
                new Page<>(request.getPageNum(), request.getPageSize()), wrapper);

        List<OrderVO> voList = page.getRecords().stream()
                .map(this::convertToVO)
                .collect(Collectors.toList());

        return PageResponse.of(page.getTotal(), request.getPageNum(), request.getPageSize(), voList);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public OrderVO updateOrderStatus(OrderStatusUpdateRequest request) {
        Order order = orderMapper.findByOrderNo(request.getOrderNo());
        if (order == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "Order not found: " + request.getOrderNo());
        }

        int currentStatus = order.getStatus();
        int newStatus = request.getNewStatus();

        // Validate status transition
        validateStatusTransition(currentStatus, newStatus);

        // Apply the transition
        order.setStatus(newStatus);
        LocalDateTime now = LocalDateTime.now();

        switch (Objects.requireNonNull(OrderStatus.fromCode(newStatus))) {
            case PAID -> order.setPaymentTime(now);
            case SHIPPED -> order.setShipTime(now);
            case COMPLETED -> order.setCompleteTime(now);
            case CANCELLED -> {
                order.setCancelTime(now);
                // Release stock for cancelled order
                List<OrderItem> items = orderItemMapper.findByOrderId(order.getId());
                for (OrderItem item : items) {
                    releaseStock(item.getProductId(), item.getQuantity());
                }
            }
            case REFUNDING -> {
                // No timestamp field for refunding, just set status
            }
            case REFUNDED -> {
                // Release stock on refund
                List<OrderItem> items = orderItemMapper.findByOrderId(order.getId());
                for (OrderItem item : items) {
                    releaseStock(item.getProductId(), item.getQuantity());
                }
            }
        }

        if (request.getRemark() != null) {
            order.setRemark(request.getRemark());
        }

        orderMapper.updateById(order);

        // Update hot cache if exists
        String hotKey = TenantKeyHelper.buildRedisKey(HOT_ORDERS_PREFIX, order.getUserId().toString());
        if (Boolean.TRUE.equals(redisTemplate.hasKey(hotKey))) {
            redisTemplate.opsForZSet().add(hotKey, order.getOrderNo(), System.currentTimeMillis());
        }

        log.info("Order status updated: orderNo={}, from {} to {}", request.getOrderNo(), currentStatus, newStatus);
        return convertToVO(order);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public OrderVO cancelOrder(String orderNo) {
        Order order = orderMapper.findByOrderNo(orderNo);
        if (order == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "Order not found: " + orderNo);
        }

        int currentStatus = order.getStatus();
        // Allow cancel only if not completed or already cancelled
        if (currentStatus == OrderStatus.COMPLETED.getCode()
                || currentStatus == OrderStatus.CANCELLED.getCode()
                || currentStatus == OrderStatus.REFUNDED.getCode()) {
            throw new BusinessException(ResultCode.BAD_REQUEST,
                    "Order cannot be cancelled in its current state: " + OrderStatus.fromCode(currentStatus));
        }

        order.setStatus(OrderStatus.CANCELLED.getCode());
        order.setCancelTime(LocalDateTime.now());
        orderMapper.updateById(order);

        // Release stock
        List<OrderItem> items = orderItemMapper.findByOrderId(order.getId());
        for (OrderItem item : items) {
            releaseStock(item.getProductId(), item.getQuantity());
        }

        log.info("Order cancelled: orderNo={}", orderNo);
        return convertToVO(order);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public OrderVO processPayment(String orderNo) {
        Order order = orderMapper.findByOrderNo(orderNo);
        if (order == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "Order not found: " + orderNo);
        }

        if (order.getStatus() != OrderStatus.PENDING_PAYMENT.getCode()) {
            throw new BusinessException(ResultCode.BAD_REQUEST,
                    "Order is not in PENDING_PAYMENT state. Current status: "
                            + OrderStatus.fromCode(order.getStatus()));
        }

        // Simulate payment processing logic
        // In production, this would integrate with a payment gateway
        order.setStatus(OrderStatus.PAID.getCode());
        order.setPaymentTime(LocalDateTime.now());
        orderMapper.updateById(order);

        log.info("Payment processed for order: orderNo={}", orderNo);
        return convertToVO(order);
    }

    @Override
    public PageResponse<OrderVO> getRecentOrders(Long userId, int page, int size) {
        // Try Redis ZSet first (hot data, last 30 days)
        String hotKey = TenantKeyHelper.buildRedisKey(HOT_ORDERS_PREFIX, userId.toString());

        // Calculate Redis ZSet range (0-indexed)
        long start = (long) (page - 1) * size;
        long end = (long) page * size - 1;

        Set<Object> orderNoObjects = redisTemplate.opsForZSet()
                .reverseRange(hotKey, start, end);

        if (orderNoObjects != null && !orderNoObjects.isEmpty()) {
            Set<String> orderNos = orderNoObjects.stream()
                    .map(Object::toString)
                    .collect(Collectors.toSet());

            // Query orders by orderNo from DB
            List<Order> orders = orderMapper.findByOrderNos(orderNos);
            // Preserve the order from ZSet (reverse chronological)
            Map<String, Order> orderMap = orders.stream()
                    .collect(Collectors.toMap(Order::getOrderNo, o -> o));

            List<Order> sortedOrders = new ArrayList<>();
            for (Object obj : orderNoObjects) {
                Order o = orderMap.get(obj.toString());
                if (o != null) {
                    sortedOrders.add(o);
                }
            }

            List<OrderVO> voList = sortedOrders.stream()
                    .map(this::convertToVO)
                    .collect(Collectors.toList());

            // Get total count from ZSet
            Long total = redisTemplate.opsForZSet().size(hotKey);
            return PageResponse.of(total != null ? total : 0, page, size, voList);
        }

        // Fallback to DB page query
        LambdaQueryWrapper<Order> wrapper = new LambdaQueryWrapper<Order>()
                .eq(Order::getUserId, userId)
                .orderByDesc(Order::getCreateTime);

        IPage<Order> dbPage = orderMapper.selectPage(new Page<>(page, size), wrapper);
        List<OrderVO> voList = dbPage.getRecords().stream()
                .map(this::convertToVO)
                .collect(Collectors.toList());

        return PageResponse.of(dbPage.getTotal(), page, size, voList);
    }

    // ========== Private helper methods ==========

    private String generateOrderNo() {
        String datePart = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        String randomPart = String.format("%08d", ThreadLocalRandom.current().nextInt(100000000));
        return datePart + randomPart;
    }

    private BigDecimal calculateTotal(List<OrderItemDTO> items) {
        return items.stream()
                .map(item -> item.getPrice().multiply(BigDecimal.valueOf(item.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private void lockStock(Long productId, Integer quantity) {
        // For MVP: direct DB update within the same transaction
        // In production, this would call the product-service InventoryService via Feign
        try {
            int updated = orderMapper.updateStockLock(productId, quantity);
            if (updated == 0) {
                throw new BusinessException(ResultCode.BAD_REQUEST,
                        "Insufficient stock for product: " + productId);
            }
            log.debug("Locked {} units for product {}", quantity, productId);
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("Failed to lock stock for product {}: {}", productId, e.getMessage());
            throw new BusinessException(ResultCode.INTERNAL_ERROR,
                    "Failed to lock stock for product: " + productId);
        }
    }

    private void releaseStock(Long productId, Integer quantity) {
        try {
            int updated = orderMapper.updateStockRelease(productId, quantity);
            if (updated == 0) {
                log.warn("Failed to release stock for product {} (quantity: {}). Inventory record may not exist.", productId, quantity);
            } else {
                log.debug("Released {} units for product {}", quantity, productId);
            }
        } catch (Exception e) {
            log.error("Failed to release stock for product {}: {}", productId, e.getMessage());
        }
    }

    private void validateStatusTransition(int currentStatus, int newStatus) {
        if (currentStatus == newStatus) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "Order is already in status: "
                    + OrderStatus.fromCode(currentStatus));
        }

        switch (Objects.requireNonNull(OrderStatus.fromCode(currentStatus))) {
            case PENDING_PAYMENT -> {
                // Can transition to: PAID, CANCELLED
                if (newStatus != OrderStatus.PAID.getCode() && newStatus != OrderStatus.CANCELLED.getCode()) {
                    throw new BusinessException(ResultCode.BAD_REQUEST,
                            "Cannot transition from PENDING_PAYMENT to " + OrderStatus.fromCode(newStatus));
                }
            }
            case PAID -> {
                // Can transition to: SHIPPED, CANCELLED, REFUNDING
                if (newStatus != OrderStatus.SHIPPED.getCode()
                        && newStatus != OrderStatus.CANCELLED.getCode()
                        && newStatus != OrderStatus.REFUNDING.getCode()) {
                    throw new BusinessException(ResultCode.BAD_REQUEST,
                            "Cannot transition from PAID to " + OrderStatus.fromCode(newStatus));
                }
            }
            case SHIPPED -> {
                // Can transition to: COMPLETED
                if (newStatus != OrderStatus.COMPLETED.getCode()) {
                    throw new BusinessException(ResultCode.BAD_REQUEST,
                            "Cannot transition from SHIPPED to " + OrderStatus.fromCode(newStatus));
                }
            }
            case COMPLETED -> {
                // Can transition to: REFUNDING
                if (newStatus != OrderStatus.REFUNDING.getCode()) {
                    throw new BusinessException(ResultCode.BAD_REQUEST,
                            "Cannot transition from COMPLETED to " + OrderStatus.fromCode(newStatus));
                }
            }
            case CANCELLED -> throw new BusinessException(ResultCode.BAD_REQUEST,
                    "Cannot transition from CANCELLED");
            case REFUNDING -> {
                // Can transition to: REFUNDED
                if (newStatus != OrderStatus.REFUNDED.getCode()) {
                    throw new BusinessException(ResultCode.BAD_REQUEST,
                            "Cannot transition from REFUNDING to " + OrderStatus.fromCode(newStatus));
                }
            }
            case REFUNDED -> throw new BusinessException(ResultCode.BAD_REQUEST,
                    "Cannot transition from REFUNDED");
        }
    }

    private OrderVO convertToVO(Order order) {
        List<OrderItem> items = orderItemMapper.findByOrderId(order.getId());

        List<OrderItemVO> itemVOs = items.stream()
                .map(item -> OrderItemVO.builder()
                        .id(item.getId())
                        .productId(item.getProductId())
                        .productName(item.getProductName())
                        .productImage(item.getProductImage())
                        .price(item.getPrice())
                        .quantity(item.getQuantity())
                        .subtotal(item.getSubtotal())
                        .build())
                .collect(Collectors.toList());

        return OrderVO.builder()
                .id(order.getId())
                .orderNo(order.getOrderNo())
                .userId(order.getUserId())
                .totalAmount(order.getTotalAmount())
                .statusCode(order.getStatus())
                .statusDesc(OrderStatus.fromCode(order.getStatus()).name())
                .receiverName(order.getReceiverName())
                .receiverPhone(order.getReceiverPhone())
                .receiverAddress(order.getReceiverAddress())
                .remark(order.getRemark())
                .items(itemVOs)
                .paymentTime(order.getPaymentTime())
                .shipTime(order.getShipTime())
                .completeTime(order.getCompleteTime())
                .cancelTime(order.getCancelTime())
                .createTime(order.getCreateTime())
                .updateTime(order.getUpdateTime())
                .build();
    }

    private Long getCurrentUserId() {
        return UserContext.getCurrentUserId();
    }
}
