package com.tenant.dynamic.ds.sync.rabbit;

import com.tenant.dynamic.ds.spi.SyncProvider;
import com.tenant.dynamic.ds.sync.model.DataSourceSyncMsg;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

public class RabbitMqSyncProvider implements SyncProvider {

    private static final Logger log = LoggerFactory.getLogger(RabbitMqSyncProvider.class);

    private final RabbitTemplate rabbitTemplate;
    private final String exchangeName;
    private final String routingKey;
    private final CopyOnWriteArrayList<SyncHandler> handlers = new CopyOnWriteArrayList<>();
    private final Set<String> processedMessageIds = ConcurrentHashMap.newKeySet();

    public RabbitMqSyncProvider(RabbitTemplate rabbitTemplate, String exchangeName, String routingKey) {
        this.rabbitTemplate = rabbitTemplate;
        this.exchangeName = exchangeName;
        this.routingKey = routingKey;
    }

    @Override
    public void broadcast(DataSourceSyncMsg message) {
        rabbitTemplate.convertAndSend(exchangeName, routingKey, message);
        log.info("Broadcasted sync message: operation={}, tenantId={}", message.getOperation(), message.getTenantId());
    }

    @Override
    public void registerHandler(SyncHandler handler) {
        handlers.add(handler);
    }

    @RabbitListener(queues = "${tenant.datasource.sync.queue-name:tenant.ds.sync.queue}")
    public void handleSyncMessage(DataSourceSyncMsg message) {
        if (message == null || message.getMessageId() == null) {
            log.warn("Received null or invalid sync message");
            return;
        }
        if (!processedMessageIds.add(message.getMessageId())) {
            log.debug("Duplicate sync message ignored: {}", message.getMessageId());
            return;
        }
        log.info("Received sync message: operation={}, tenantId={}", message.getOperation(), message.getTenantId());
        for (SyncHandler handler : handlers) {
            try {
                handler.onMessage(message);
            } catch (Exception e) {
                log.error("SyncHandler failed to process message: {}", message.getMessageId(), e);
            }
        }
    }
}
