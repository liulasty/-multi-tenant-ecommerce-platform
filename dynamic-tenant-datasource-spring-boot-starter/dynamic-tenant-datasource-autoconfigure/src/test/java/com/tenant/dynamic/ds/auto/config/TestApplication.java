package com.tenant.dynamic.ds.auto.config;

import com.tenant.dynamic.ds.cache.redis.RedisCacheManager;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

import static org.mockito.Mockito.mock;

@SpringBootApplication
public class TestApplication {

    @Bean
    public RedisCacheManager redisCacheManager() {
        return mock(RedisCacheManager.class);
    }
}
