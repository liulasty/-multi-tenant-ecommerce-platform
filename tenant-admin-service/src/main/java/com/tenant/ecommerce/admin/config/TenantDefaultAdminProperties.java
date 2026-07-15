package com.tenant.ecommerce.admin.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "tenant.default-admin")
public class TenantDefaultAdminProperties {

    /** 是否在创建租户时自动生成默认管理员账号 */
    private boolean enabled = true;

    /** 管理员用户名模板, {tenantId} 会被替换为实际租户 ID */
    private String usernamePattern = "admin_{tenantId}";

    /** 初始密码 */
    private String initialPassword = "Admin@123456";

    /** 是否强制首次登录修改密码 */
    private boolean forceChangePassword = true;
}
