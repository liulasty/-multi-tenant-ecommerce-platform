package com.tenant.ecommerce.order.service;

import com.tenant.ecommerce.common.api.PageResponse;
import com.tenant.ecommerce.order.dto.OrderCreateRequest;
import com.tenant.ecommerce.order.dto.OrderPageRequest;
import com.tenant.ecommerce.order.dto.OrderStatusUpdateRequest;
import com.tenant.ecommerce.order.dto.OrderVO;
import com.tenant.ecommerce.order.entity.Order;

import java.util.List;

public interface OrderService {

    /**
     * Create a new order with distributed lock, rate limiting, inventory deduction,
     * and async event publishing.
     */
    OrderVO createOrder(OrderCreateRequest request);

    /**
     * Get order by primary key ID.
     */
    OrderVO getOrderById(Long id);

    /**
     * Get order by unique order number.
     */
    Order getOrderByOrderNo(String orderNo);

    /**
     * Get paginated orders for a user with optional filters.
     */
    PageResponse<OrderVO> getUserOrders(OrderPageRequest request);

    /**
     * Update order status with transition validation.
     */
    OrderVO updateOrderStatus(OrderStatusUpdateRequest request);

    /**
     * Cancel an order, releasing stock and sending notification.
     */
    OrderVO cancelOrder(String orderNo);

    /**
     * Simulate payment processing, changing status from PENDING_PAYMENT to PAID.
     */
    OrderVO processPayment(String orderNo);

    /**
     * Get recent orders for a user. Attempts Redis ZSet first (hot data, last 30 days),
     * falls back to DB pagination.
     */
    PageResponse<OrderVO> getRecentOrders(Long userId, int page, int size);
}
