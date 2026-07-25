package com.tenant.dynamic.ds.sync.rabbit;

import com.tenant.dynamic.ds.cache.DatasourceCacheManager;
import com.tenant.dynamic.ds.core.router.DynamicDataSource;
import com.tenant.dynamic.ds.sync.model.DataSourceSyncMsg;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * @deprecated Phase1 SPI 重构过渡类，Phase2 完全移除，请使用 {@link com.tenant.dynamic.ds.spi.SyncProvider} SPI 接口替代
 */
@Deprecated
public class DataSourceSyncConsumer {

    private static final Logger log = LoggerFactory.getLogger(DataSourceSyncConsumer.class);

    private final DynamicDataSource dynamicDataSource;
    private final DatasourceCacheManager cacheManager;
    private final Set<String> processedMessageIds = ConcurrentHashMap.newKeySet();

    public DataSourceSyncConsumer(DynamicDataSource dynamicDataSource, DatasourceCacheManager cacheManager) {
        this.dynamicDataSource = dynamicDataSource;
        this.cacheManager = cacheManager;
    }

    @RabbitListener(queues = "${tenant.datasource.sync.queue-name:tenant.ds.sync.queue}")
    public void handleSyncMessage(DataSourceSyncMsg message) {
        try {
            if (message == null || message.getMessageId() == null) {
                log.warn("Received null or invalid sync message");
                return;
            }
            if (processedMessageIds.contains(message.getMessageId())) {
                log.debug("Duplicate sync message ignored: {}", message.getMessageId());
                return;
            }
            processedMessageIds.add(message.getMessageId());
            log.info("Processing sync message: operation={}, tenantId={}", message.getOperation(), message.getTenantId());

            switch (message.getOperation()) {
                case ADD, UPDATE -> {
                    if (message.getDatasourceConfig() != null) {
                        cacheManager.put(message.getDatasourceConfig());
                        dynamicDataSource.addDataSource(message.getTenantId(), message.getDatasourceConfig());
                    }
                }
                case DELETE -> {
                    cacheManager.evict(message.getTenantId());
                    dynamicDataSource.removeDataSource(message.getTenantId());
                }
            }
        } catch (Exception e) {
            log.error("Failed to process sync message {}: {}",
                message != null ? message.getMessageId() : "null", e.getMessage(), e);
        }
    }
}
