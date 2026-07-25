package com.tenant.dynamic.ds.spi;

import com.tenant.dynamic.ds.util.DatasourceConfig;

public interface DatasourceCache {

    /** 获取缓存配置，返回 null 表示未命中 */
    DatasourceConfig get(String tenantId);

    /** 写入 / 更新缓存 */
    void put(DatasourceConfig config);

    /** 失效指定租户的缓存 */
    void evict(String tenantId);
}
