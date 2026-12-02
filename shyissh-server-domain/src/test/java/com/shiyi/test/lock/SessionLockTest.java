package com.shiyi.test.lock;

import com.shiyi.domain.lock.service.impl.LocalSessionLock;
import org.junit.Test;

import java.time.Duration;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * T-RDS-002~005 的本地降级行为。
 */
public class SessionLockTest {

    private final LocalSessionLock lock = new LocalSessionLock();

    @Test
    public void should_lock_and_reject_other_owner() {
        assertTrue(lock.tryLock("s1", "u1", Duration.ofSeconds(30)));
        assertFalse(lock.tryLock("s1", "u2", Duration.ofSeconds(30)));
    }

    @Test
    public void should_allow_same_owner_reentry() {
        assertTrue(lock.tryLock("s1", "u1", Duration.ofSeconds(30)));
        assertTrue(lock.tryLock("s1", "u1", Duration.ofSeconds(30)));
    }

    @Test
    public void should_unlock() {
        lock.tryLock("s1", "u1", Duration.ofSeconds(30));
        lock.unlock("s1", "u1");
        assertTrue(lock.tryLock("s1", "u2", Duration.ofSeconds(30)));
    }

    @Test
    public void should_expire() throws Exception {
        assertTrue(lock.tryLock("s1", "u1", Duration.ofMillis(50)));
        Thread.sleep(80);
        assertTrue(lock.tryLock("s1", "u2", Duration.ofSeconds(30)));
    }
}