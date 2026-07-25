package com.tenant.demo.custom.spi;

import com.tenant.dynamic.ds.spi.SyncProvider;
import com.tenant.dynamic.ds.sync.model.DataSourceSyncMsg;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 自定义 SyncProvider：Noop 实现，丢弃所有同步消息。
 */
@Slf4j
@Component
public class NoopSyncProvider implements SyncProvider {

    @Override
    public void broadcast(DataSourceSyncMsg message) {
        log.info("[CustomSync] Noop: discarded {} message for tenant '{}'",
                message.getOperation(), message.getTenantId());
    }

    @Override
    public void registerHandler(SyncHandler handler) {
        log.info("[CustomSync] Noop: registerHandler called (ignored)");
    }
}
