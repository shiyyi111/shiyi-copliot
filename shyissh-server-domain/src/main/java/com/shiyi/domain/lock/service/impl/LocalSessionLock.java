package com.shiyi.domain.lock.service.impl;

import com.shiyi.domain.lock.service.SessionLock;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 本地会话锁：单机正确，不跨实例。
 */
public class LocalSessionLock implements SessionLock {

    private final Map<String, Entry> locks = new ConcurrentHashMap<>();

    @Override
    public synchronized boolean tryLock(String sessionId, String owner, Duration ttl) {
        long now = System.currentTimeMillis();
        Entry entry = locks.compute(sessionId, (key, existing) -> {
            if (existing == null || existing.expiresAt <= now || existing.owner.equals(owner)) {
                return new Entry(owner, now + ttl.toMillis());
            }
            return existing;
        });
        return entry.owner.equals(owner) && entry.expiresAt > now;
    }

    @Override
    public synchronized void unlock(String sessionId, String owner) {
        locks.computeIfPresent(sessionId, (key, entry) -> entry.owner.equals(owner) ? null : entry);
    }

    private record Entry(String owner, long expiresAt) {
    }
}