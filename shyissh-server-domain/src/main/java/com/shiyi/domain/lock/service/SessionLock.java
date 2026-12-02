package com.shiyi.domain.lock.service;

import java.time.Duration;

/**
 * 会话锁：Redis 可用时用 Redis，否则本地实现。
 */
public interface SessionLock {

    boolean tryLock(String sessionId, String owner, Duration ttl);

    void unlock(String sessionId, String owner);
}