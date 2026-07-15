package com.tenant.dynamic.ds.sync.rabbit;

import com.tenant.dynamic.ds.sync.model.DataSourceSyncMsg;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

public class DataSourceSyncProducer {

    private static final Logger log = LoggerFactory.getLogger(DataSourceSyncProducer.class);

    private final RabbitTemplate rabbitTemplate;
    private final String exchangeName;
    private final String routingKey;

    public DataSourceSyncProducer(RabbitTemplate rabbitTemplate, String exchangeName, String routingKey) {
        this.rabbitTemplate = rabbitTemplate;
        this.exchangeName = exchangeName;
        this.routingKey = routingKey;
    }

    public void sendSyncMessage(DataSourceSyncMsg message) {
        try {
            rabbitTemplate.convertAndSend(exchangeName, routingKey, message);
            log.info("Sent sync message: operation={}, tenantId={}, msgId={}",
                message.getOperation(), message.getTenantId(), message.getMessageId());
        } catch (Exception e) {
            log.error("Failed to send sync message for tenant '{}': {}",
                message.getTenantId(), e.getMessage(), e);
        }
    }
}
