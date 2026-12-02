package com.shiyi.test.execute;

import com.shiyi.domain.execute.model.entity.ExecResult;
import com.shiyi.domain.execute.service.impl.InMemoryCommandExecutor;
import org.junit.Test;

import java.time.Duration;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * T-EXE-001~004 / 011 / 012。
 */
public class ExecutorTest {

    private final InMemoryCommandExecutor executor = new InMemoryCommandExecutor();

    @Test
    public void should_succeed_on_exit_zero() {
        ExecResult result = executor.execute("s1", "df -h", Duration.ofSeconds(5));
        assertTrue(result.success());
        assertEquals(0, result.exitCode());
    }

    @Test
    public void should_fail_on_nonzero_exit_and_keep_stderr() {
        executor.stub("s2", new ExecResult("s2", 1, "", "permission denied", false, false));
        ExecResult result = executor.execute("s2", "rm /etc/x", Duration.ofSeconds(5));
        assertFalse(result.success());
        assertEquals(1, result.exitCode());
        assertEquals("permission denied", result.stderr());
    }

    @Test
    public void should_mark_timeout() {
        executor.stub("s3", new ExecResult("s3", -1, "partial", "", true, false));
        ExecResult result = executor.execute("s3", "tail -f /var/log/x", Duration.ofSeconds(1));
        assertFalse(result.success());
        assertTrue(result.timedOut());
        assertEquals("partial", result.stdout());
    }

    @Test
    public void should_skip_duplicate_step() {
        executor.execute("s4", "df -h", Duration.ofSeconds(5));
        ExecResult second = executor.execute("s4", "df -h", Duration.ofSeconds(5));
        assertTrue(second.skipped());
        assertTrue(second.success() || second.skipped());
    }
}