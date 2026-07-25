package com.tenant.dynamic.ds.spi;

import javax.sql.DataSource;
import java.util.Map;

@FunctionalInterface
public interface RoutingStrategy {

    /**
     * @param tenantId       当前线程上下文中的租户标识（可能为 null）
     * @param allDataSources 已注册的全部数据源快照（只读，key=tenantId）
     * @return 匹配到的 lookupKey，返回 null 表示回退到默认数据源
     */
    String determineLookupKey(String tenantId, Map<String, DataSource> allDataSources);
}
