package com.shiyi.config;

import com.shiyi.domain.lock.service.SessionLock;
import com.shiyi.domain.lock.service.impl.LocalSessionLock;
import com.shiyi.infrastructure.redis.RedisSessionLock;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;

@Configuration
public class SessionLockConfig {

    @Bean
    @ConditionalOnProperty(name = "app.redis.enabled", havingValue = "true", matchIfMissing = true)
    public SessionLock redisSessionLock(StringRedisTemplate redis) {
        return new RedisSessionLock(redis, new LocalSessionLock());
    }

    @Bean
    @ConditionalOnProperty(name = "app.redis.enabled", havingValue = "false")
    public SessionLock localSessionLock() {
        return new LocalSessionLock();
    }
}