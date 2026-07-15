package com.tenant.dynamic.ds.auto.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "tenant.datasource.cache")
public class CacheProperties {
    private boolean localEnable = true;
    private long redisExpireSeconds = 3600;
    private int localMaxSize = 1000;
    private int localExpireMinutes = 30;

    public boolean isLocalEnable() { return localEnable; }
    public void setLocalEnable(boolean localEnable) { this.localEnable = localEnable; }
    public long getRedisExpireSeconds() { return redisExpireSeconds; }
    public void setRedisExpireSeconds(long redisExpireSeconds) { this.redisExpireSeconds = redisExpireSeconds; }
    public int getLocalMaxSize() { return localMaxSize; }
    public void setLocalMaxSize(int localMaxSize) { this.localMaxSize = localMaxSize; }
    public int getLocalExpireMinutes() { return localExpireMinutes; }
    public void setLocalExpireMinutes(int localExpireMinutes) { this.localExpireMinutes = localExpireMinutes; }
}
