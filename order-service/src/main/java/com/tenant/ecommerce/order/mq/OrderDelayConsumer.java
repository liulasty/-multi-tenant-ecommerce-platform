package com.tenant.ecommerce.order.mq;

import com.tenant.dynamic.ds.core.context.TenantContext;
import com.tenant.ecommerce.common.constant.OrderStatus;
import com.tenant.ecommerce.order.config.RabbitMQConfig;
import com.tenant.ecommerce.order.entity.Order;
import com.tenant.ecommerce.order.service.OrderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Consumer for delayed order cancellation (dead letter queue).
 * <p>
 * Restores TenantContext from the incoming Order message before processing,
 * because the downstream {@link OrderService#cancelOrder} call relies on
 * {@link com.tenant.ecommerce.common.tenant.TenantKeyHelper} which requires
 * a valid tenant ID in the current thread context.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "spring.rabbitmq.enabled", havingValue = "true", matchIfMissing = true)
public class OrderDelayConsumer {

    private final OrderService orderService;

    /**
     * Consumes messages from the dead letter queue after the delay TTL has expired.
     * If the order is still PENDING_PAYMENT, auto-cancel it.
     */
    @RabbitListener(queues = RabbitMQConfig.ORDER_DLQ)
    public void handleOrderDelayCheck(Order order) {
        TenantContext.setTenantId(order.getTenantId());
        try {
            log.info("Received delayed cancel check for orderNo: {}, tenantId: {}",
                    order.getOrderNo(), order.getTenantId());

            Order existingOrder = orderService.getOrderByOrderNo(order.getOrderNo());
            if (existingOrder != null
                    && OrderStatus.PENDING_PAYMENT.getCode() == existingOrder.getStatus()) {
                log.info("Order {} still unpaid after timeout, auto-cancelling.", order.getOrderNo());
                orderService.cancelOrder(order.getOrderNo());
            } else {
                log.info("Order {} already processed (status: {}), skipping delay cancel.",
                        order.getOrderNo(),
                        existingOrder != null ? existingOrder.getStatus() : "not found");
            }
        } catch (Exception e) {
            log.error("Failed to handle delayed cancel check for orderNo: {}", order.getOrderNo(), e);
        } finally {
            TenantContext.clearAll();
        }
    }
}
