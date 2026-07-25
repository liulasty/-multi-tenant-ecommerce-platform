package com.tenant.demo.custom.spi;

import com.tenant.dynamic.ds.spi.DatasourceCache;
import com.tenant.dynamic.ds.util.DatasourceConfig;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.concurrent.ConcurrentHashMap;

/**
 * 自定义 DatasourceCache：基于 ConcurrentHashMap 的纯内存缓存。
 */
@Slf4j
@Component
public class InMemoryDatasourceCache implements DatasourceCache {

    private final ConcurrentHashMap<String, DatasourceConfig> cache = new ConcurrentHashMap<>();

    @Override
    public DatasourceConfig get(String tenantId) {
        DatasourceConfig config = cache.get(tenantId);
        log.info("[CustomCache] GET tenant '{}': {}", tenantId, config != null ? "HIT" : "MISS");
        return config;
    }

    @Override
    public void put(DatasourceConfig config) {
        cache.put(config.getTenantId(), config);
        log.info("[CustomCache] PUT tenant '{}'", config.getTenantId());
    }

    @Override
    public void evict(String tenantId) {
        cache.remove(tenantId);
        log.info("[CustomCache] EVICT tenant '{}'", tenantId);
    }
}
