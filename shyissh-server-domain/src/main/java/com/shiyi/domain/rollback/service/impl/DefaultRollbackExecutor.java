package com.shiyi.domain.rollback.service.impl;

import com.shiyi.domain.agent.service.tool.guard.CommandGuard;
import com.shiyi.domain.change.model.entity.ChangeRequest;
import com.shiyi.domain.change.model.entity.ChangeStep;
import com.shiyi.domain.execute.model.entity.ExecResult;
import com.shiyi.domain.execute.model.entity.ExecutionContext;
import com.shiyi.domain.execute.service.CommandExecutor;
import com.shiyi.domain.rollback.model.entity.RollbackResult;
import com.shiyi.domain.rollback.model.valobj.RollbackStatus;
import com.shiyi.domain.rollback.service.RollbackExecutor;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/**
 * 逆序回滚已执行步骤；失败显式记录，不静默。
 */
public class DefaultRollbackExecutor implements RollbackExecutor {

    private static final Duration TIMEOUT = Duration.ofSeconds(60);

    private final CommandExecutor executor;

    public DefaultRollbackExecutor(CommandExecutor executor) {
        this.executor = executor;
    }

    @Override
    public RollbackResult rollback(ChangeRequest change, Set<Integer> executedSeqs) {
        return rollback(change, executedSeqs, ExecutionContext.empty());
    }

    @Override
    public RollbackResult rollback(ChangeRequest change, Set<Integer> executedSeqs, ExecutionContext context) {
        List<ChangeStep> steps = new ArrayList<>(change.getRollbackSteps());
        steps.sort(Comparator.comparingInt(ChangeStep::getSeq).reversed());
        List<String> done = new ArrayList<>();
        List<String> failures = new ArrayList<>();
        for (ChangeStep step : steps) {
            if (executedSeqs != null && !executedSeqs.contains(step.getSeq())) {
                continue;
            }
            // 回滚命令也过安全规则：预登记的回滚步骤同样可能被篡改或复制错。
            CommandGuard.Verdict verdict = CommandGuard.inspect(step.getCommand());
            if (verdict.level() == CommandGuard.Level.BLOCK) {
                failures.add(step.getId() + ": BLOCKED " + verdict.reason());
                continue;
            }
            ExecResult result = executor.execute(step.getId(), step.getCommand(), TIMEOUT, context);
            if (result.success() || result.skipped()) {
                done.add(step.getId());
            } else {
                failures.add(step.getId() + ": exit=" + result.exitCode()
                        + (result.timedOut() ? " timeout" : ""));
            }
        }
        return RollbackResult.builder()
                .changeId(change.getId())
                .status(failures.isEmpty() ? RollbackStatus.ROLLED_BACK : RollbackStatus.ROLLBACK_FAILED)
                .rolledBackSteps(done)
                .failures(failures)
                .build();
    }
}