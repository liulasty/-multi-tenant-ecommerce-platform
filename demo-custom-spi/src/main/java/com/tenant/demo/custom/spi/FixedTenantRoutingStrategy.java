package com.tenant.demo.custom.spi;

import com.tenant.dynamic.ds.spi.RoutingStrategy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import javax.sql.DataSource;
import java.util.Map;

/**
 * 自定义 RoutingStrategy：强制租户固定为 test001 实现路由降级。
 */
@Slf4j
@Component
public class FixedTenantRoutingStrategy implements RoutingStrategy {

    @Override
    public String determineLookupKey(String tenantId, Map<String, DataSource> dataSourceMap) {
        // 如果 tenantId 为 test001，则返回 test001；否则返回 null 触发 fallback
        String fixed = "test001";
        if (fixed.equals(tenantId)) {
            log.info("[CustomRouting] Tenant '{}' matched fixed tenant, routing to '{}'", tenantId, fixed);
            return fixed;
        }
        if (tenantId == null) {
            log.info("[CustomRouting] No tenant context, returning null (fallback)");
            return null;
        }
        // 找不到时尝试用默认路由
        log.info("[CustomRouting] Tenant '{}' != test001, falling back", tenantId);
        return dataSourceMap.containsKey(tenantId) ? tenantId : null;
    }
}
