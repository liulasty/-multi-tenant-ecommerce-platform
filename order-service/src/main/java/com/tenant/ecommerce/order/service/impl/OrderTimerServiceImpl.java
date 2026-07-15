package com.tenant.ecommerce.order.service.impl;

import com.tenant.dynamic.ds.core.context.TenantContext;
import com.tenant.dynamic.ds.core.router.DynamicDataSource;
import com.tenant.ecommerce.common.constant.OrderStatus;
import com.tenant.ecommerce.order.entity.Order;
import com.tenant.ecommerce.order.entity.OrderItem;
import com.tenant.ecommerce.order.mapper.OrderItemMapper;
import com.tenant.ecommerce.order.mapper.OrderMapper;
import com.tenant.ecommerce.order.service.OrderTimerService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderTimerServiceImpl implements OrderTimerService {

    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final DynamicDataSource dynamicDataSource;

    @Value("${order.payment-timeout-minutes:30}")
    private int paymentTimeoutMinutes;

    /**
     * Scheduled task that runs every 60 seconds across all registered tenants.
     * For each tenant, finds unpaid orders older than {@code paymentTimeoutMinutes}
     * and auto-cancels them, releasing inventory.
     */
    @Override
    @Scheduled(fixedRate = 60000)
    public void autoCancelExpiredOrders() {
        java.util.Map<String, javax.sql.DataSource> tenants = dynamicDataSource.getCurrentDataSources();
        if (tenants.isEmpty()) {
            log.debug("No tenant datasources registered, skipping auto-cancel task");
            return;
        }

        for (String tenantId : tenants.keySet()) {
            TenantContext.setTenantId(tenantId);
            try {
                List<Order> expiredOrders = orderMapper.findPendingPaymentOrdersOlderThan(paymentTimeoutMinutes);
                if (expiredOrders.isEmpty()) {
                    continue;
                }
                log.info("Found {} expired unpaid orders for tenant '{}'", expiredOrders.size(), tenantId);
                for (Order order : expiredOrders) {
                    try {
                        cancelOrderInternal(order.getOrderNo());
                    } catch (Exception e) {
                        log.error("Failed to auto-cancel order {} for tenant '{}': {}",
                                order.getOrderNo(), tenantId, e.getMessage(), e);
                    }
                }
            } catch (Exception e) {
                log.warn("Auto-cancel check failed for tenant '{}': {}", tenantId, e.getMessage());
            } finally {
                TenantContext.clearAll();
            }
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void checkAndCancelOrder(String orderNo) {
        cancelOrderInternal(orderNo);
    }

    @Transactional(rollbackFor = Exception.class)
    public void cancelOrderInternal(String orderNo) {
        Order order = orderMapper.findByOrderNo(orderNo);
        if (order == null) {
            log.warn("Order {} not found for auto-cancel", orderNo);
            return;
        }
        if (order.getStatus() != OrderStatus.PENDING_PAYMENT.getCode()) {
            log.debug("Order {} is no longer pending payment, skipping auto-cancel", orderNo);
            return;
        }

        order.setStatus(OrderStatus.CANCELLED.getCode());
        order.setCancelTime(LocalDateTime.now());
        orderMapper.updateById(order);

        List<OrderItem> items = orderItemMapper.findByOrderId(order.getId());
        for (OrderItem item : items) {
            try {
                orderMapper.updateStockRelease(item.getProductId(), item.getQuantity());
            } catch (Exception e) {
                log.error("Failed to release stock for product {}: {}", item.getProductId(), e.getMessage());
            }
        }
        log.info("Auto-cancelled expired unpaid order: orderNo={}", orderNo);
    }
}
