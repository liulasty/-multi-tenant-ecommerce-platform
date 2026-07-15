package com.tenant.ecommerce.order.service.impl;

import com.tenant.dynamic.ds.core.context.TenantContext;
import com.tenant.ecommerce.common.api.ResultCode;
import com.tenant.ecommerce.common.exception.BusinessException;
import com.tenant.ecommerce.common.exception.LockAcquisitionException;
import com.tenant.ecommerce.common.tenant.UserContext;
import com.tenant.ecommerce.order.dto.OrderCreateRequest;
import com.tenant.ecommerce.order.dto.OrderCreateRequest.OrderItemDTO;
import com.tenant.ecommerce.order.dto.OrderStatusUpdateRequest;
import com.tenant.ecommerce.order.dto.OrderVO;
import com.tenant.ecommerce.order.entity.Order;
import com.tenant.ecommerce.order.entity.OrderItem;
import com.tenant.ecommerce.order.limit.OrderRateLimiter;
import com.tenant.ecommerce.order.mapper.OrderItemMapper;
import com.tenant.ecommerce.order.mapper.OrderMapper;
import com.tenant.ecommerce.order.mq.OrderEventPublisher;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.ZSetOperations;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class OrderServiceImplTest {

    @Mock private OrderMapper orderMapper;
    @Mock private OrderItemMapper orderItemMapper;
    @Mock private RedissonClient redissonClient;
    @Mock private RedisTemplate<String, Object> redisTemplate;
    @Mock private OrderRateLimiter orderRateLimiter;
    @Mock private OrderEventPublisher orderEventPublisher;
    @Mock private RLock rLock;
    @Mock private ValueOperations<String, Object> valueOps;
    @Mock private ZSetOperations<String, Object> zSetOps;

    @Captor private ArgumentCaptor<Order> orderCaptor;

    private OrderServiceImpl orderService;
    private MockedStatic<UserContext> userContextMock;

    @BeforeEach
    void setUp() {
        TenantContext.setTenantId("T001");
        userContextMock = mockStatic(UserContext.class);
        userContextMock.when(UserContext::getCurrentUserId).thenReturn(1L);

        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        when(redisTemplate.opsForZSet()).thenReturn(zSetOps);

        orderService = new OrderServiceImpl(orderMapper, orderItemMapper, redissonClient,
                redisTemplate, orderRateLimiter, orderEventPublisher);
    }

    @AfterEach
    void tearDown() {
        userContextMock.close();
        TenantContext.clearAll();
    }

    // ==================== createOrder ====================

    @Test
    void createOrder_Success() throws InterruptedException {
        OrderCreateRequest request = buildValidRequest();
        when(redissonClient.getLock(anyString())).thenReturn(rLock);
        when(rLock.tryLock(3L, 10L, TimeUnit.SECONDS)).thenReturn(true);
        when(rLock.isHeldByCurrentThread()).thenReturn(true);
        when(orderMapper.updateStockLock(anyLong(), anyInt())).thenReturn(1);
        when(orderMapper.insert(any(Order.class))).thenAnswer(invocation -> {
            Order o = invocation.getArgument(0);
            o.setId(100L);
            return 1;
        });
        when(orderItemMapper.insert(any(OrderItem.class))).thenReturn(1);

        OrderVO result = orderService.createOrder(request);

        assertNotNull(result);
        assertEquals(1L, result.getUserId());
        assertEquals(0, result.getStatusCode()); // PENDING_PAYMENT
        assertNotNull(result.getOrderNo());
        assertTrue(result.getOrderNo().startsWith(java.time.LocalDateTime.now()
                .format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd"))));

        verify(orderMapper).insert(orderCaptor.capture());
        Order savedOrder = orderCaptor.getValue();
        assertEquals("T001", savedOrder.getTenantId());
        assertEquals("Test Receiver", savedOrder.getReceiverName());

        verify(orderMapper).updateStockLock(1001L, 2);
        verify(orderMapper).updateStockLock(1002L, 1);
        verify(orderEventPublisher).publishOrderCreated(any(Order.class));
        verify(orderEventPublisher).publishOrderDelayCheck(any(Order.class), anyInt());
        verify(zSetOps).add(anyString(), anyString(), anyDouble());
        verify(rLock).unlock();
    }

    @Test
    void createOrder_LockAcquisitionFailure() throws InterruptedException {
        OrderCreateRequest request = buildValidRequest();
        when(redissonClient.getLock(anyString())).thenReturn(rLock);
        when(rLock.tryLock(3L, 10L, TimeUnit.SECONDS)).thenReturn(false);

        assertThrows(LockAcquisitionException.class, () -> orderService.createOrder(request));
        verify(orderMapper, never()).insert(any(Order.class));
    }

    @Test
    void createOrder_EmptyItems_ThrowsException() {
        OrderCreateRequest request = buildValidRequest();
        request.setItems(List.of());
        when(redissonClient.getLock(anyString())).thenReturn(rLock);
        try {
            when(rLock.tryLock(3L, 10L, TimeUnit.SECONDS)).thenReturn(true);
        } catch (InterruptedException e) {
            fail("Unexpected InterruptedException");
        }

        BusinessException ex = assertThrows(BusinessException.class,
                () -> orderService.createOrder(request));
        assertEquals(ResultCode.BAD_REQUEST.getCode(), ex.getErrorCode());
        verify(orderMapper, never()).insert(any(Order.class));
    }

    @Test
    void createOrder_InsufficientStock_ThrowsException() throws InterruptedException {
        OrderCreateRequest request = buildValidRequest();
        when(redissonClient.getLock(anyString())).thenReturn(rLock);
        when(rLock.tryLock(3L, 10L, TimeUnit.SECONDS)).thenReturn(true);
        when(orderMapper.updateStockLock(anyLong(), anyInt())).thenReturn(0);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> orderService.createOrder(request));
        assertEquals(ResultCode.BAD_REQUEST.getCode(), ex.getErrorCode());
    }

    // ==================== cancelOrder ====================

    @Test
    void cancelOrder_Success() {
        Order order = buildPendingOrder();
        when(orderMapper.findByOrderNo("ORD20260715TEST")).thenReturn(order);
        when(orderItemMapper.findByOrderId(order.getId())).thenReturn(List.of(
                buildOrderItem(1001L, 2),
                buildOrderItem(1002L, 1)
        ));
        when(orderMapper.updateStockRelease(1001L, 2)).thenReturn(1);
        when(orderMapper.updateStockRelease(1002L, 1)).thenReturn(1);

        OrderVO result = orderService.cancelOrder("ORD20260715TEST");

        assertEquals(4, result.getStatusCode()); // CANCELLED
        verify(orderMapper).updateStockRelease(1001L, 2);
        verify(orderMapper).updateStockRelease(1002L, 1);
    }

    @Test
    void cancelOrder_AlreadyCompleted_ThrowsException() {
        Order order = new Order();
        order.setStatus(3); // COMPLETED
        when(orderMapper.findByOrderNo("ORD-COMPLETED")).thenReturn(order);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> orderService.cancelOrder("ORD-COMPLETED"));
        assertEquals(ResultCode.BAD_REQUEST.getCode(), ex.getErrorCode());
        verify(orderMapper, never()).updateById(Mockito.isA(Order.class));
    }

    @Test
    void cancelOrder_NotFound_ThrowsException() {
        when(orderMapper.findByOrderNo("NONEXISTENT")).thenReturn(null);
        BusinessException ex = assertThrows(BusinessException.class,
                () -> orderService.cancelOrder("NONEXISTENT"));
        assertEquals(ResultCode.NOT_FOUND.getCode(), ex.getErrorCode());
    }

    // ==================== processPayment ====================

    @Test
    void processPayment_Success() {
        Order order = buildPendingOrder();
        when(orderMapper.findByOrderNo("ORD20260715PAY")).thenReturn(order);

        OrderVO result = orderService.processPayment("ORD20260715PAY");

        assertEquals(1, result.getStatusCode()); // PAID
        assertNotNull(result.getPaymentTime());
    }

    @Test
    void processPayment_WrongStatus_ThrowsException() {
        Order order = new Order();
        order.setStatus(3); // COMPLETED, not PENDING_PAYMENT
        when(orderMapper.findByOrderNo("ORD-PAID")).thenReturn(order);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> orderService.processPayment("ORD-PAID"));
        assertEquals(ResultCode.BAD_REQUEST.getCode(), ex.getErrorCode());
    }

    // ==================== updateOrderStatus ====================

    @Test
    void updateOrderStatus_ValidTransition() {
        Order order = buildPendingOrder();
        when(orderMapper.findByOrderNo("ORD-TRANSITION")).thenReturn(order);

        OrderStatusUpdateRequest req = new OrderStatusUpdateRequest();
        req.setOrderNo("ORD-TRANSITION");
        req.setNewStatus(1); // PENDING_PAYMENT → PAID

        OrderVO result = orderService.updateOrderStatus(req);

        assertEquals(1, result.getStatusCode());
        verify(orderMapper).updateById(any(Order.class));
    }

    @Test
    void updateOrderStatus_InvalidTransition_ThrowsException() {
        Order order = buildPendingOrder();
        when(orderMapper.findByOrderNo("ORD-BAD")).thenReturn(order);

        OrderStatusUpdateRequest req = new OrderStatusUpdateRequest();
        req.setOrderNo("ORD-BAD");
        req.setNewStatus(3); // PENDING_PAYMENT → COMPLETED (invalid)

        BusinessException ex = assertThrows(BusinessException.class,
                () -> orderService.updateOrderStatus(req));
        assertEquals(ResultCode.BAD_REQUEST.getCode(), ex.getErrorCode());
    }

    // ==================== getOrderById ====================

    @Test
    void getOrderById_NotFound_ThrowsException() {
        when(orderMapper.selectById(999L)).thenReturn(null);
        BusinessException ex = assertThrows(BusinessException.class,
                () -> orderService.getOrderById(999L));
        assertEquals(ResultCode.NOT_FOUND.getCode(), ex.getErrorCode());
    }

    @Test
    void getOrderById_Success() {
        Order order = buildPendingOrder();
        order.setId(1L);
        when(orderMapper.selectById(1L)).thenReturn(order);
        when(orderItemMapper.findByOrderId(1L)).thenReturn(List.of());

        OrderVO result = orderService.getOrderById(1L);

        assertNotNull(result);
        assertEquals("ORD20260715TEST", result.getOrderNo());
    }

    // ==================== helpers ====================

    private OrderCreateRequest buildValidRequest() {
        OrderCreateRequest req = new OrderCreateRequest();
        req.setReceiverName("Test Receiver");
        req.setReceiverPhone("13800138000");
        req.setReceiverAddress("123 Test St");
        req.setRemark("Test order");

        OrderItemDTO item1 = new OrderItemDTO();
        item1.setProductId(1001L);
        item1.setProductName("Test Product A");
        item1.setPrice(BigDecimal.valueOf(100));
        item1.setQuantity(2);

        OrderItemDTO item2 = new OrderItemDTO();
        item2.setProductId(1002L);
        item2.setProductName("Test Product B");
        item2.setPrice(BigDecimal.valueOf(50));
        item2.setQuantity(1);

        req.setItems(List.of(item1, item2));
        return req;
    }

    private Order buildPendingOrder() {
        Order order = new Order();
        order.setId(1L);
        order.setOrderNo("ORD20260715TEST");
        order.setUserId(1L);
        order.setTenantId("T001");
        order.setStatus(0); // PENDING_PAYMENT
        order.setTotalAmount(BigDecimal.valueOf(250));
        order.setReceiverName("Test Receiver");
        order.setReceiverPhone("13800138000");
        order.setReceiverAddress("123 Test St");
        return order;
    }

    private OrderItem buildOrderItem(Long productId, int quantity) {
        OrderItem item = new OrderItem();
        item.setProductId(productId);
        item.setQuantity(quantity);
        return item;
    }
}
