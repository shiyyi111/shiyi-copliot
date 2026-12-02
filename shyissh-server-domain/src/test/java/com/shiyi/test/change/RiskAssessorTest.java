package com.shiyi.test.change;

import com.shiyi.domain.change.model.entity.ChangeRequest;
import com.shiyi.domain.change.model.entity.ChangeStep;
import com.shiyi.domain.change.model.valobj.RiskLevel;
import com.shiyi.domain.change.service.RiskAssessor;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;

/**
 * T-RISK-001~006。
 */
public class RiskAssessorTest {

    private final RiskAssessor assessor = new RiskAssessor();

    @Test
    public void should_be_low_for_readonly() {
        assertEquals(RiskLevel.LOW, assessor.assess(plan("df -h")));
    }

    @Test
    public void should_be_medium_for_normal_confirm() {
        assertEquals(RiskLevel.MEDIUM, assessor.assess(plan("rm -rf /var/log/*.log.1")));
    }

    @Test
    public void should_be_high_for_dangerous() {
        assertEquals(RiskLevel.HIGH, assessor.assess(plan("rm -rf /")));
    }

    @Test
    public void should_be_high_for_shutdown() {
        assertEquals(RiskLevel.HIGH, assessor.assess(plan("shutdown -h now")));
    }

    @Test
    public void should_be_high_without_rollback() {
        ChangeRequest request = plan("df -h");
        request.setRollbackSteps(new ArrayList<>());
        assertEquals(RiskLevel.HIGH, assessor.assess(request));
    }

    private ChangeRequest plan(String command) {
        return ChangeRequest.builder()
                .steps(List.of(ChangeStep.builder().seq(1).command(command).build()))
                .rollbackSteps(List.of(ChangeStep.builder().seq(1).command("echo rollback").build()))
                .build();
    }
}