package com.tenant.dynamic.ds.cache;

import com.tenant.dynamic.ds.cache.caffeine.LocalCacheManager;
import com.tenant.dynamic.ds.cache.redis.RedisCacheManager;
import com.tenant.dynamic.ds.util.DatasourceConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DatasourceCacheManagerTest {

    @Mock
    private RedisTemplate<String, Object> redisTemplate;

    @Mock
    private ValueOperations<String, Object> valueOps;

    private LocalCacheManager localCache;
    private RedisCacheManager redisCache;
    private DatasourceCacheManager cacheManager;
    private DatasourceConfig config;

    @BeforeEach
    void setUp() {
        lenient().when(redisTemplate.opsForValue()).thenReturn(valueOps);
        localCache = new LocalCacheManager(100, 30);
        redisCache = new RedisCacheManager(redisTemplate, 3600);
        cacheManager = new DatasourceCacheManager(localCache, redisCache, true);
        config = new DatasourceConfig("tenant-cache", "jdbc:h2:mem:cachedb", "sa", "");
    }

    @Test
    void shouldCacheInLocalAfterRedisFetch() {
        when(valueOps.get("tenant:ds:config:tenant-cache")).thenReturn(config);
        DatasourceConfig result = cacheManager.get("tenant-cache");
        assertNotNull(result);
        assertEquals("tenant-cache", result.getTenantId());
        DatasourceConfig cached = cacheManager.get("tenant-cache");
        assertNotNull(cached);
        verify(valueOps, times(1)).get(anyString());
    }

    @Test
    void shouldPutToBothCaches() {
        cacheManager.put(config);
        verify(valueOps).set(eq("tenant:ds:config:tenant-cache"), eq(config), eq(3600L), any());
        assertNotNull(localCache.get("tenant-cache"));
    }

    @Test
    void shouldEvictFromBothCaches() {
        localCache.put("tenant-cache", config);
        cacheManager.evict("tenant-cache");
        assertNull(localCache.get("tenant-cache"));
        verify(redisTemplate).delete("tenant:ds:config:tenant-cache");
    }
}
