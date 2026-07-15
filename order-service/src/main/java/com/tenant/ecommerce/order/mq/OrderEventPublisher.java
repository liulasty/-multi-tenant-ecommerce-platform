package com.tenant.ecommerce.order.mq;

import com.tenant.ecommerce.order.config.RabbitMQConfig;
import com.tenant.ecommerce.order.entity.Order;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "spring.rabbitmq.enabled", havingValue = "true", matchIfMissing = true)
public class OrderEventPublisher {

    private final RabbitTemplate rabbitTemplate;

    /**
     * Publish order created event.
     */
    public void publishOrderCreated(Order order) {
        try {
            rabbitTemplate.convertAndSend(
                    RabbitMQConfig.ORDER_EXCHANGE,
                    RabbitMQConfig.ORDER_CREATED_ROUTING_KEY,
                    order);
            log.info("Published order created event for orderNo: {}", order.getOrderNo());
        } catch (Exception e) {
            log.error("Failed to publish order created event for orderNo: {}", order.getOrderNo(), e);
        }
    }

    /**
     * Publish inventory deduction event.
     */
    public void publishInventoryDeduct(Order order) {
        try {
            rabbitTemplate.convertAndSend(
                    RabbitMQConfig.ORDER_EXCHANGE,
                    RabbitMQConfig.ORDER_INVENTORY_ROUTING_KEY,
                    order);
            log.info("Published inventory deduct event for orderNo: {}", order.getOrderNo());
        } catch (Exception e) {
            log.error("Failed to publish inventory deduct event for orderNo: {}", order.getOrderNo(), e);
        }
    }

    /**
     * Publish a delayed message to auto-cancel the order if not paid within the specified minutes.
     */
    public void publishOrderDelayCheck(Order order, int delayMinutes) {
        try {
            long delayMs = delayMinutes * 60 * 1000L;
            rabbitTemplate.convertAndSend(
                    RabbitMQConfig.ORDER_EXCHANGE,
                    RabbitMQConfig.ORDER_DELAY_ROUTING_KEY,
                    order,
                    message -> {
                        message.getMessageProperties().setExpiration(String.valueOf(delayMs));
                        return message;
                    });
            log.info("Published order delay check for orderNo: {} (delay: {} minutes)", order.getOrderNo(), delayMinutes);
        } catch (Exception e) {
            log.error("Failed to publish order delay check for orderNo: {}", order.getOrderNo(), e);
        }
    }
}
