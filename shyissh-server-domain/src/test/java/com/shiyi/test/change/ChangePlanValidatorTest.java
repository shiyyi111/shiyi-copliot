package com.shiyi.test.change;

import com.shiyi.domain.change.model.entity.ChangeRequest;
import com.shiyi.domain.change.model.entity.ChangeStep;
import com.shiyi.domain.change.service.ChangePlanValidator;
import com.shiyi.domain.verify.model.entity.VerificationCheck;
import com.shiyi.domain.verify.model.entity.VerificationPlan;
import com.shiyi.domain.verify.model.valobj.CheckType;
import com.shiyi.domain.verify.model.valobj.OnFail;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

/**
 * T-CHG-001 / 002 / 003 / 005。
 */
public class ChangePlanValidatorTest {

    private final ChangePlanValidator validator = new ChangePlanValidator();

    @Test
    public void should_accept_complete_plan() {
        validator.validateForApproval(validPlan());
    }

    @Test(expected = IllegalArgumentException.class)
    public void should_reject_plan_without_rollback() {
        ChangeRequest plan = validPlan();
        plan.setRollbackSteps(new ArrayList<>());
        validator.validateForApproval(plan);
    }

    @Test(expected = IllegalArgumentException.class)
    public void should_reject_plan_without_verification() {
        ChangeRequest plan = validPlan();
        plan.setVerification(null);
        validator.validateForApproval(plan);
    }

    @Test(expected = IllegalArgumentException.class)
    public void should_reject_plan_with_mismatched_rollback_steps() {
        ChangeRequest plan = validPlan();
        plan.setRollbackSteps(List.of(step(2, "systemctl start nginx")));
        validator.validateForApproval(plan);
    }

    @Test(expected = IllegalArgumentException.class)
    public void should_reject_plan_with_too_many_steps() {
        ChangeRequest plan = validPlan();
        List<ChangeStep> steps = new ArrayList<>();
        for (int i = 1; i <= 11; i++) {
            steps.add(step(i, "echo " + i));
        }
        plan.setSteps(steps);
        validator.validateForApproval(plan);
    }

    private ChangeRequest validPlan() {
        return ChangeRequest.builder()
                .target("nginx")
                .action("restart")
                .steps(List.of(step(1, "systemctl restart nginx")))
                .rollbackSteps(List.of(step(1, "systemctl start nginx")))
                .verification(VerificationPlan.builder()
                        .checks(List.of(VerificationCheck.builder()
                                .id("c1")
                                .type(CheckType.COMMAND)
                                .target("systemctl is-active nginx")
                                .expected("active")
                                .timeoutMs(5000)
                                .onFail(OnFail.ROLLBACK)
                                .build()))
                        .build())
                .build();
    }

    private ChangeStep step(int seq, String command) {
        return ChangeStep.builder()
                .id("s" + seq)
                .seq(seq)
                .command(command)
                .description(command)
                .build();
    }
}