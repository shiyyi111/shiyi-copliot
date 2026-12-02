package com.shiyi.domain.verify.service.impl;

import com.shiyi.domain.agent.service.tool.guard.CommandGuard;
import com.shiyi.domain.execute.model.entity.ExecResult;
import com.shiyi.domain.execute.model.entity.ExecutionContext;
import com.shiyi.domain.execute.service.CommandExecutor;
import com.shiyi.domain.verify.model.entity.CheckResult;
import com.shiyi.domain.verify.model.entity.VerificationCheck;
import com.shiyi.domain.verify.model.valobj.CheckType;
import com.shiyi.domain.verify.model.valobj.VerificationStatus;
import com.shiyi.domain.verify.service.CheckRunner;

import java.time.Duration;

/**
 * 验证项执行器：COMMAND 类型通过 SSH 实跑，HTTP/METRIC/LOG 目前显式返回 UNKNOWN。
 *
 * <p>为什么 UNKNOWN 不返回 PASS：验证没跑成不等于验证通过；
 * 把 UNKNOWN 当 PASS 会让“未验证”的变更进入完成状态。HTTP/METRIC/LOG 需要
 * 外部探针，当前版本没有接入，就诚实地说不知道。</p>
 */
public class CommandCheckRunner implements CheckRunner {

    private final CommandExecutor executor;

    private final ExecutionContext context;

    public CommandCheckRunner(CommandExecutor executor, ExecutionContext context) {
        this.executor = executor;
        this.context = context;
    }

    @Override
    public CheckResult run(VerificationCheck check) {
        if (check == null) {
            return result("", VerificationStatus.UNKNOWN, "", "", "check is null");
        }
        if (check.getType() != null && check.getType() != CheckType.COMMAND) {
            return result(check.getId(), VerificationStatus.UNKNOWN,
                    check.getExpected(), "", "unsupported check type: " + check.getType());
        }
        String command = check.getTarget();
        if (command == null || command.isBlank()) {
            return result(check.getId(), VerificationStatus.UNKNOWN,
                    check.getExpected(), "", "empty verification command");
        }
        CommandGuard.Verdict verdict = CommandGuard.inspect(command);
        if (verdict.level() == CommandGuard.Level.BLOCK) {
            // 验证命令也必须过安全规则；被拦的验证不能当成 PASS
            return result(check.getId(), VerificationStatus.UNKNOWN,
                    check.getExpected(), "", "verification command blocked: " + verdict.reason());
        }
        Duration timeout = Duration.ofMillis(check.getTimeoutMs() <= 0 ? 30_000 : check.getTimeoutMs());
        ExecResult exec = executor.execute("verify-" + check.getId(), command, timeout, context);
        if (exec.timedOut()) {
            return result(check.getId(), VerificationStatus.UNKNOWN,
                    check.getExpected(), exec.stdout(), "verification timed out");
        }
        if (!exec.success()) {
            return result(check.getId(), VerificationStatus.FAIL,
                    check.getExpected(), exec.stdout(),
                    "exit=" + exec.exitCode() + (exec.stderr().isBlank() ? "" : " " + exec.stderr()));
        }
        String expected = check.getExpected();
        if (expected != null && !expected.isBlank()
                && (exec.stdout() == null || !exec.stdout().contains(expected))) {
            return result(check.getId(), VerificationStatus.FAIL,
                    expected, exec.stdout(), "expected fragment not found");
        }
        return result(check.getId(), VerificationStatus.PASS, expected, exec.stdout(), "ok");
    }

    private CheckResult result(String checkId, VerificationStatus status,
                               String expected, String actual, String message) {
        return CheckResult.builder()
                .checkId(checkId)
                .status(status)
                .expected(expected)
                .actual(actual == null ? "" : actual)
                .message(message)
                .build();
    }
}