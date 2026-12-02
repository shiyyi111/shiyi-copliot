package com.shiyi.domain.execute.service.impl;

import com.shiyi.domain.execute.model.entity.ExecResult;
import com.shiyi.domain.execute.model.entity.ExecutionContext;
import com.shiyi.domain.execute.service.CommandExecutor;
import com.shiyi.domain.ssh.adapter.port.ITerminalSessionPort;
import com.shiyi.domain.ssh.service.ISshTerminalService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;

/**
 * 真实 SSH 命令执行器。
 *
 * <p>为什么不用 {@code ChannelExec} 的 exit status：现有 SSH 层是持久 shell（ChannelShell），
 * 一个终端会话里连续执行多条命令，拿不到每条命令的 exit status。这里在命令末尾追加哨兵：
 * <pre>
 *   { 命令
 *   } 2>&1
 *   __copilot_rc=$?
 *   printf '\n__COPILOT_EXIT_CODE__%s\n' "$__copilot_rc"
 * </pre>
 * stdout/stderr 合并（2&gt;&amp;1），哨兵单独一行；解析最后一个哨兵即可得到 exit code。
 * 合并 stderr 是有意的：当前链路只把一段文本回给模型，分开反而要改 ExecResult 的上层契约。</p>
 *
 * <p>同一 terminalSessionId 用分段锁串行：同一台机器的同一个 shell 不能并发写，
 * 否则输出会串台。分段锁最多让不同会话偶尔多等一次，不会像 map 一样只增不减。</p>
 */
public class SshCommandExecutor implements CommandExecutor {

    private static final Logger log = LoggerFactory.getLogger(SshCommandExecutor.class);

    /** 哨兵：必须足够不可能出现在正常输出里。 */
    static final String EXIT_MARKER = "__COPILOT_EXIT_CODE__";

    private static final int LOCK_STRIPES = 64;

    private static final long DEFAULT_TIMEOUT_MS = 60_000L;

    private final ITerminalSessionPort terminalPort;

    private final ISshTerminalService terminalService;

    private final Object[] locks = new Object[LOCK_STRIPES];

    public SshCommandExecutor(ITerminalSessionPort terminalPort, ISshTerminalService terminalService) {
        this.terminalPort = terminalPort;
        this.terminalService = terminalService;
        for (int i = 0; i < LOCK_STRIPES; i++) {
            locks[i] = new Object();
        }
    }

    @Override
    public ExecResult execute(String stepId, String command, Duration timeout) {
        return execute(stepId, command, timeout, ExecutionContext.empty());
    }

    @Override
    public ExecResult execute(String stepId, String command, Duration timeout, ExecutionContext context) {
        if (command == null || command.isBlank()) {
            return new ExecResult(stepId, 0, "", "", false, true);
        }
        if (context == null || !context.hasTerminal()) {
            return new ExecResult(stepId, 1, "",
                    "NO_TERMINAL_SESSION: 变更执行需要一个已打开的终端会话", false, false);
        }
        String sessionId = context.terminalSessionId();
        if (terminalPort == null || !terminalPort.sessionExists(sessionId)) {
            return new ExecResult(stepId, 1, "",
                    "TERMINAL_NOT_FOUND: " + sessionId, false, false);
        }

        long timeoutMs = timeout == null || timeout.isZero() || timeout.isNegative()
                ? DEFAULT_TIMEOUT_MS : timeout.toMillis();
        String wrapped = wrap(command);
        synchronized (lockFor(sessionId)) {
            try {
                String raw = terminalPort.executeCommandAndWait(sessionId, wrapped, timeoutMs);
                return parse(stepId, raw == null ? "" : raw);
            } catch (Exception e) {
                log.error("[executor] SSH 执行异常 session={} step={}", sessionId, stepId, e);
                return new ExecResult(stepId, -2, "", String.valueOf(e.getMessage()), false, false);
            }
        }
    }

    /**
     * 包装命令：先执行原命令，再输出一个 exit code 哨兵。
     * 用 {@code { ... }} 包起来是为了让 stderr 重定向覆盖整条命令。
     */
    static String wrap(String command) {
        return "{ " + command + "\n} 2>&1\n"
                + "__copilot_rc=$?\n"
                + "printf '\\n" + EXIT_MARKER + "%s\\n' \"$__copilot_rc\"";
    }

    static ExecResult parse(String stepId, String raw) {
        int index = raw.lastIndexOf(EXIT_MARKER);
        if (index < 0) {
            // 没有哨兵：命令超时/被中断，输出是不完整的
            return new ExecResult(stepId, -1, raw.strip(), "", true, false);
        }
        int end = raw.indexOf('\n', index);
        String exitText = raw.substring(index + EXIT_MARKER.length(),
                end < 0 ? raw.length() : end).trim();
        int exitCode;
        try {
            exitCode = Integer.parseInt(exitText);
        } catch (NumberFormatException e) {
            exitCode = -1;
        }
        String stdout = raw.substring(0, index).strip();
        return new ExecResult(stepId, exitCode, stdout, "", false, false);
    }

    private Object lockFor(String sessionId) {
        return locks[Math.floorMod(sessionId.hashCode(), LOCK_STRIPES)];
    }
}