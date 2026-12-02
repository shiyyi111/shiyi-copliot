package com.shiyi.test.change;

import com.shiyi.domain.change.model.entity.ChangeRequest;
import com.shiyi.domain.change.model.entity.ChangeStep;
import com.shiyi.domain.change.service.ChangePlanHasher;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

/**
 * T-CHG-006 / 007：planHash 稳定性与篡改检测。
 */
public class ChangePlanHasherTest {

    @Test
    public void should_be_stable_for_same_plan() {
        assertEquals(ChangePlanHasher.hash(plan("systemctl restart nginx")),
                ChangePlanHasher.hash(plan("systemctl restart nginx")));
    }

    @Test
    public void should_change_when_step_changes() {
        assertNotEquals(ChangePlanHasher.hash(plan("systemctl restart nginx")),
                ChangePlanHasher.hash(plan("systemctl stop nginx")));
    }

    private ChangeRequest plan(String command) {
        return ChangeRequest.builder()
                .target("nginx")
                .action("restart")
                .steps(List.of(ChangeStep.builder().seq(1).command(command).build()))
                .rollbackSteps(List.of(ChangeStep.builder().seq(1).command("systemctl start nginx").build()))
                .build();
    }
}