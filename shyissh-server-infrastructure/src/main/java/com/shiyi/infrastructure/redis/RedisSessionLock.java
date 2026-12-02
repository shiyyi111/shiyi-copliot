package com.shiyi.infrastructure.redis;

import com.shiyi.domain.lock.service.SessionLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;

import java.time.Duration;
import java.util.List;

/**
 * Redis 会话锁：SET NX PX + Lua 释放；Redis 异常时回退本地锁。
 */
public class RedisSessionLock implements SessionLock {

    private static final Logger log = LoggerFactory.getLogger(RedisSessionLock.class);
    private static final String PREFIX = "copilot:lock:session:";
    private static final DefaultRedisScript<Long> UNLOCK_SCRIPT = new DefaultRedisScript<>(
            "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('del', KEYS[1]) else return 0 end",
            Long.class);

    private final StringRedisTemplate redis;
    private final SessionLock fallback;

    public RedisSessionLock(StringRedisTemplate redis, SessionLock fallback) {
        this.redis = redis;
        this.fallback = fallback;
    }

    @Override
    public boolean tryLock(String sessionId, String owner, Duration ttl) {
        try {
            Boolean ok = redis.opsForValue().setIfAbsent(key(sessionId), owner, ttl);
            return Boolean.TRUE.equals(ok);
        } catch (RuntimeException e) {
            log.warn("[redis] lock failed, fallback local: {}", e.getMessage());
            return fallback.tryLock(sessionId, owner, ttl);
        }
    }

    @Override
    public void unlock(String sessionId, String owner) {
        try {
            redis.execute(UNLOCK_SCRIPT, List.of(key(sessionId)), owner);
        } catch (RuntimeException e) {
            log.warn("[redis] unlock failed, fallback local: {}", e.getMessage());
            fallback.unlock(sessionId, owner);
        }
    }

    private String key(String sessionId) {
        return PREFIX + sessionId;
    }
}