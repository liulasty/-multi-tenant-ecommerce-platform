package com.tenant.ecommerce.order.config;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnProperty(name = "spring.rabbitmq.enabled", havingValue = "true", matchIfMissing = true)
public class RabbitMQConfig {

    private static final Logger log = LoggerFactory.getLogger(RabbitMQConfig.class);

    private final RabbitTemplate rabbitTemplate;

    public RabbitMQConfig(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    @PostConstruct
    public void configurePublisherConfirmsAndReturns() {
        this.rabbitTemplate.setMandatory(true);
        this.rabbitTemplate.setConfirmCallback((correlationData, ack, cause) -> {
            if (ack) {
                log.debug("Message confirmed: id={}", correlationData != null ? correlationData.getId() : "null");
            } else {
                log.error("Message delivery FAILED: id={}, cause={}",
                        correlationData != null ? correlationData.getId() : "null", cause);
            }
        });
        this.rabbitTemplate.setReturnsCallback(returned ->
                log.warn("Message returned (unroutable): exchange={}, routingKey={}, replyCode={}, replyText={}",
                        returned.getExchange(),
                        returned.getRoutingKey(),
                        returned.getReplyCode(),
                        returned.getReplyText()));
    }

    public static final String ORDER_EXCHANGE = "order.exchange";
    public static final String ORDER_CREATED_QUEUE = "order.created.queue";
    public static final String ORDER_INVENTORY_QUEUE = "order.inventory.queue";
    public static final String ORDER_DELAY_QUEUE = "order.delay.queue";
    public static final String ORDER_DLQ = "order.dlq";
    public static final String ORDER_DLX = "order.dlx";

    public static final String ORDER_CREATED_ROUTING_KEY = "order.created";
    public static final String ORDER_INVENTORY_ROUTING_KEY = "order.inventory";
    public static final String ORDER_DELAY_ROUTING_KEY = "order.delay";

    @Bean
    public DirectExchange orderExchange() {
        return ExchangeBuilder.directExchange(ORDER_EXCHANGE)
                .durable(true)
                .build();
    }

    @Bean
    public Queue orderCreatedQueue() {
        return QueueBuilder.durable(ORDER_CREATED_QUEUE)
                .build();
    }

    @Bean
    public Queue orderInventoryQueue() {
        return QueueBuilder.durable(ORDER_INVENTORY_QUEUE)
                .build();
    }

    @Bean
    public Queue orderDelayQueue() {
        return QueueBuilder.durable(ORDER_DELAY_QUEUE)
                .deadLetterExchange(ORDER_DLX)
                .deadLetterRoutingKey(ORDER_DELAY_ROUTING_KEY)
                .ttl(30 * 60 * 1000) // 30 minutes default TTL
                .build();
    }

    @Bean
    public Queue orderDlq() {
        return QueueBuilder.durable(ORDER_DLQ)
                .build();
    }

    @Bean
    public DirectExchange orderDlx() {
        return ExchangeBuilder.directExchange(ORDER_DLX)
                .durable(true)
                .build();
    }

    @Bean
    public Binding orderCreatedBinding() {
        return BindingBuilder.bind(orderCreatedQueue())
                .to(orderExchange())
                .with(ORDER_CREATED_ROUTING_KEY);
    }

    @Bean
    public Binding orderInventoryBinding() {
        return BindingBuilder.bind(orderInventoryQueue())
                .to(orderExchange())
                .with(ORDER_INVENTORY_ROUTING_KEY);
    }

    @Bean
    public Binding orderDelayBinding() {
        return BindingBuilder.bind(orderDelayQueue())
                .to(orderExchange())
                .with(ORDER_DELAY_ROUTING_KEY);
    }

    @Bean
    public Binding orderDlqBinding() {
        return BindingBuilder.bind(orderDlq())
                .to(orderDlx())
                .with(ORDER_DELAY_ROUTING_KEY);
    }
}
