package com.shiyi.test.copilot;

import com.shiyi.domain.lock.service.impl.LocalSessionLock;
import com.shiyi.infrastructure.redis.RedisSessionLock;
import jakarta.annotation.Resource;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.junit4.SpringRunner;

import java.time.Duration;
import java.util.UUID;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * 真实 Redis 锁集成测试（db3，密码走 REDIS_PASSWORD）。
 */
@RunWith(SpringRunner.class)
@SpringBootTest(properties = {
        "app.copilot.store=memory",
        "app.redis.enabled=true"
})
public class RedisSessionLockIntegrationTest {

    @Resource
    private StringRedisTemplate redis;

    @Test
    public void should_lock_unlock_and_reject_other_owner() {
        RedisSessionLock lock = new RedisSessionLock(redis, new LocalSessionLock());
        String sessionId = "it-lock-" + UUID.randomUUID();
        assertTrue(lock.tryLock(sessionId, "owner-1", Duration.ofSeconds(10)));
        assertFalse(lock.tryLock(sessionId, "owner-2", Duration.ofSeconds(10)));
        lock.unlock(sessionId, "owner-1");
        assertTrue(lock.tryLock(sessionId, "owner-2", Duration.ofSeconds(10)));
        lock.unlock(sessionId, "owner-2");
    }
}