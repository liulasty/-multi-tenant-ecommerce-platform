package com.tenant.dynamic.ds.util;

import java.util.Objects;

public class DatasourceConfig {

    private String tenantId;
    private String url;
    private String username;
    private String password;
    private String driverClassName;
    private Integer maxPoolSize;
    private Long connectionTimeoutMs;
    private Long leakDetectionThresholdMs;
    private Boolean autoCommit;

    public DatasourceConfig() {}

    public DatasourceConfig(String tenantId, String url, String username, String password) {
        this.tenantId = tenantId;
        this.url = url;
        this.username = username;
        this.password = password;
        this.driverClassName = DatabaseType.fromUrl(url).getDriverClassName();
    }

    public String getTenantId() { return tenantId; }
    public void setTenantId(String tenantId) { this.tenantId = tenantId; }
    public String getUrl() { return url; }
    public void setUrl(String url) {
        this.url = url;
        if (url != null && driverClassName == null) {
            this.driverClassName = DatabaseType.fromUrl(url).getDriverClassName();
        }
    }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
    public String getDriverClassName() { return driverClassName; }
    public void setDriverClassName(String driverClassName) { this.driverClassName = driverClassName; }
    public Integer getMaxPoolSize() { return maxPoolSize; }
    public void setMaxPoolSize(Integer maxPoolSize) { this.maxPoolSize = maxPoolSize; }
    public Long getConnectionTimeoutMs() { return connectionTimeoutMs; }
    public void setConnectionTimeoutMs(Long connectionTimeoutMs) { this.connectionTimeoutMs = connectionTimeoutMs; }
    public Long getLeakDetectionThresholdMs() { return leakDetectionThresholdMs; }
    public void setLeakDetectionThresholdMs(Long leakDetectionThresholdMs) { this.leakDetectionThresholdMs = leakDetectionThresholdMs; }
    public Boolean getAutoCommit() { return autoCommit; }
    public void setAutoCommit(Boolean autoCommit) { this.autoCommit = autoCommit; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof DatasourceConfig that)) return false;
        return Objects.equals(tenantId, that.tenantId)
            && Objects.equals(url, that.url)
            && Objects.equals(username, that.username);
    }

    @Override
    public int hashCode() {
        return Objects.hash(tenantId, url, username);
    }
}
