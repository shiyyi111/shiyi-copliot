package com.shiyi.domain.execute.service.impl;

import com.shiyi.domain.execute.model.entity.ExecResult;
import com.shiyi.domain.execute.model.entity.ExecutionContext;
import com.shiyi.domain.ssh.adapter.port.ITerminalSessionPort;
import org.junit.Test;

import java.time.Duration;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * SSH 执行器 exit code 哨兵解析；不依赖真实机器。
 */
public class SshCommandExecutorTest {

    @Test
    public void should_parse_exit_zero_and_stdout() {
        String raw = "total 0\ndrwxr-xr-x 2 root root 6 Jan 1 00:00 x\n\n"
                + SshCommandExecutor.EXIT_MARKER + "0\n";
        ExecResult result = SshCommandExecutor.parse("s1", raw);
        assertEquals(0, result.exitCode());
        assertTrue(result.success());
        assertTrue(result.stdout().contains("total 0"));
        assertFalse(result.timedOut());
    }

    @Test
    public void should_parse_non_zero_exit() {
        ExecResult result = SshCommandExecutor.parse("s1",
                "permission denied\n" + SshCommandExecutor.EXIT_MARKER + "1\n");
        assertEquals(1, result.exitCode());
        assertFalse(result.success());
        assertTrue(result.stdout().contains("permission denied"));
    }

    @Test
    public void should_mark_timeout_when_marker_missing() {
        ExecResult result = SshCommandExecutor.parse("s1", "partial output");
        assertTrue(result.timedOut());
        assertFalse(result.success());
    }

    @Test
    public void should_wrap_command_with_marker_and_stderr_redirect() {
        String wrapped = SshCommandExecutor.wrap("df -h");
        assertTrue(wrapped.contains("df -h"));
        assertTrue(wrapped.contains("2>&1"));
        assertTrue(wrapped.contains(SshCommandExecutor.EXIT_MARKER));
    }

    @Test
    public void should_execute_through_terminal_port() {
        ITerminalSessionPort port = mock(ITerminalSessionPort.class);
        when(port.sessionExists("t1")).thenReturn(true);
        when(port.executeCommandAndWait(eq("t1"), contains("df -h"), anyLong()))
                .thenReturn("Filesystem  Size Used Avail\n\n" + SshCommandExecutor.EXIT_MARKER + "0\n");

        SshCommandExecutor executor = new SshCommandExecutor(port, null);
        ExecResult result = executor.execute("s1", "df -h", Duration.ofSeconds(5),
                new ExecutionContext("t1", "task", "change", "u1"));

        assertTrue(result.success());
        assertEquals(0, result.exitCode());
        assertTrue(result.stdout().contains("Filesystem"));
        verify(port).executeCommandAndWait(eq("t1"), contains("df -h"), anyLong());
    }

    @Test
    public void should_fail_without_terminal_context() {
        SshCommandExecutor executor = new SshCommandExecutor(null, null);
        ExecResult result = executor.execute("s1", "df -h", Duration.ofSeconds(5),
                ExecutionContext.empty());
        assertFalse(result.success());
        assertTrue(result.stderr().contains("NO_TERMINAL_SESSION"));
    }
}