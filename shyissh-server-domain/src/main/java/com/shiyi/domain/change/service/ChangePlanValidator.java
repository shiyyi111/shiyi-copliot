package com.shiyi.domain.change.service;

import com.shiyi.domain.change.model.entity.ChangeRequest;
import com.shiyi.domain.change.model.entity.ChangeStep;
import com.shiyi.domain.verify.model.entity.VerificationCheck;

import java.util.HashSet;
import java.util.Set;

/**
 * 变更单提交审批前的结构与安全校验。
 *
 * <p>执行阶段按主步骤 seq 记录执行台账，回滚阶段也按 seq 找对应回滚步骤。
 * 所以这里必须保证主步骤和回滚步骤一一对应，不能只检查“两边都非空”。</p>
 */
public class ChangePlanValidator {

    public static final int DEFAULT_MAX_STEPS = 10;

    private final int maxSteps;

    public ChangePlanValidator() {
        this(DEFAULT_MAX_STEPS);
    }

    public ChangePlanValidator(int maxSteps) {
        this.maxSteps = maxSteps;
    }

    public void validateForApproval(ChangeRequest change) {
        require(change != null, "CHANGE_PLAN_INVALID: change is null");
        require(change.getSteps() != null && !change.getSteps().isEmpty(),
                "CHANGE_PLAN_INVALID: steps is empty");
        require(change.getSteps().size() <= maxSteps,
                "CHANGE_PLAN_INVALID: too many steps, max=" + maxSteps);
        require(change.getRollbackSteps() != null && !change.getRollbackSteps().isEmpty(),
                "CHANGE_PLAN_INVALID: rollback steps is empty");
        require(change.getVerification() != null
                        && change.getVerification().getChecks() != null
                        && !change.getVerification().getChecks().isEmpty(),
                "CHANGE_PLAN_INVALID: verification plan is empty");

        Set<Integer> stepSeqs = validateSteps(change.getSteps());
        Set<Integer> rollbackSeqs = validateSteps(change.getRollbackSteps());
        require(stepSeqs.equals(rollbackSeqs),
                "CHANGE_PLAN_INVALID: rollback steps must match main steps one-to-one, main="
                        + stepSeqs + ", rollback=" + rollbackSeqs);

        for (VerificationCheck check : change.getVerification().getChecks()) {
            require(check != null && check.getTarget() != null && !check.getTarget().isBlank(),
                    "CHANGE_PLAN_INVALID: verification target is empty");
        }
    }

    private Set<Integer> validateSteps(java.util.List<ChangeStep> steps) {
        Set<Integer> seqs = new HashSet<>();
        for (ChangeStep step : steps) {
            require(step != null, "CHANGE_PLAN_INVALID: step is null");
            require(step.getSeq() > 0, "CHANGE_PLAN_INVALID: step seq must be positive");
            require(seqs.add(step.getSeq()), "CHANGE_PLAN_INVALID: duplicate step seq=" + step.getSeq());
            require(step.getCommand() != null && !step.getCommand().isBlank(),
                    "CHANGE_PLAN_INVALID: step command is empty, seq=" + step.getSeq());
        }
        return seqs;
    }

    private void require(boolean condition, String message) {
        if (!condition) {
            throw new IllegalArgumentException(message);
        }
    }
}