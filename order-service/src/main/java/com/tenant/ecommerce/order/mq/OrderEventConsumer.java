package com.tenant.ecommerce.order.mq;

import com.tenant.dynamic.ds.core.context.TenantContext;
import com.tenant.ecommerce.order.config.RabbitMQConfig;
import com.tenant.ecommerce.order.entity.Order;
import com.tenant.ecommerce.order.service.OrderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Consumer for order-related RabbitMQ events.
 * <p>
 * Restores TenantContext from the incoming Order message before processing,
 * ensuring TenantKeyHelper.buildLockKey() and TenantKeyHelper.buildRedisKey()
 * can resolve the tenant ID without throwing IllegalStateException.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "spring.rabbitmq.enabled", havingValue = "true", matchIfMissing = true)
public class OrderEventConsumer {

    private final OrderService orderService;

    @RabbitListener(queues = RabbitMQConfig.ORDER_CREATED_QUEUE)
    public void handleOrderCreated(Order order) {
        TenantContext.setTenantId(order.getTenantId());
        try {
            log.info("Received order created event for orderNo: {}, tenantId: {}",
                    order.getOrderNo(), order.getTenantId());
            // In a real system, this would send notifications (SMS/email/push)
            log.info("Order {} created successfully. Sending notification to user {}.",
                    order.getOrderNo(), order.getUserId());
        } catch (Exception e) {
            log.error("Failed to handle order created event for orderNo: {}", order.getOrderNo(), e);
        } finally {
            TenantContext.clearAll();
        }
    }

    @RabbitListener(queues = RabbitMQConfig.ORDER_INVENTORY_QUEUE)
    public void handleInventoryDeduct(Order order) {
        TenantContext.setTenantId(order.getTenantId());
        try {
            log.info("Received inventory deduct event for orderNo: {}, tenantId: {}",
                    order.getOrderNo(), order.getTenantId());
            // In a real system, this would confirm inventory deduction
            log.info("Inventory processed for order {} (deducted during order creation).", order.getOrderNo());
        } catch (Exception e) {
            log.error("Failed to handle inventory deduct event for orderNo: {}", order.getOrderNo(), e);
        } finally {
            TenantContext.clearAll();
        }
    }
}
