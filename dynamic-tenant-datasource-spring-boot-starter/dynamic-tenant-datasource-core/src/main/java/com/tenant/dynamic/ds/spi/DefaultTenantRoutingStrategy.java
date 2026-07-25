package com.tenant.dynamic.ds.spi;

import javax.sql.DataSource;
import java.util.Map;

public class DefaultTenantRoutingStrategy implements RoutingStrategy {

    @Override
    public String determineLookupKey(String tenantId, Map<String, DataSource> allDataSources) {
        if (tenantId == null || tenantId.isBlank()) {
            return null;
        }
        if (allDataSources.containsKey(tenantId)) {
            return tenantId;
        }
        return null;
    }
}
