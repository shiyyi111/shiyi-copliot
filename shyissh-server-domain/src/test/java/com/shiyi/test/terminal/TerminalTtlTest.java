package com.shiyi.test.terminal;

import com.shiyi.domain.terminal.service.TerminalTtlPolicy;
import org.junit.Test;

import java.time.Duration;
import java.time.Instant;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * T-TTL-001 / 004。
 */
public class TerminalTtlTest {

    private final TerminalTtlPolicy policy = new TerminalTtlPolicy(Duration.ofMinutes(30));

    @Test
    public void should_not_expire_active_terminal() {
        Instant now = Instant.now();
        assertFalse(policy.expired(now.minus(Duration.ofMinutes(10)), now));
    }

    @Test
    public void should_expire_idle_terminal() {
        Instant now = Instant.now();
        assertTrue(policy.expired(now.minus(Duration.ofMinutes(31)), now));
    }
}