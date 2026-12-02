package com.shiyi.test.rollback;

import com.shiyi.domain.change.model.entity.ChangeRequest;
import com.shiyi.domain.change.model.entity.ChangeStep;
import com.shiyi.domain.execute.model.entity.ExecResult;
import com.shiyi.domain.execute.service.impl.InMemoryCommandExecutor;
import com.shiyi.domain.rollback.model.entity.RollbackResult;
import com.shiyi.domain.rollback.model.valobj.RollbackStatus;
import com.shiyi.domain.rollback.service.impl.DefaultRollbackExecutor;
import org.junit.Test;

import java.util.List;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * T-RBK-001~003 / 009。
 */
public class RollbackExecutorTest {

    private final InMemoryCommandExecutor executor = new InMemoryCommandExecutor();
    private final DefaultRollbackExecutor rollback = new DefaultRollbackExecutor(executor);

    @Test
    public void should_rollback_executed_steps() {
        RollbackResult result = rollback.rollback(change(), Set.of(1, 2));
        assertEquals(RollbackStatus.ROLLED_BACK, result.getStatus());
        assertEquals(2, result.getRolledBackSteps().size());
    }

    @Test
    public void should_skip_unexecuted_steps() {
        RollbackResult result = rollback.rollback(change(), Set.of(1));
        assertEquals(RollbackStatus.ROLLED_BACK, result.getStatus());
        assertEquals(1, result.getRolledBackSteps().size());
    }

    @Test
    public void should_fail_explicitly() {
        executor.stub("r2", new ExecResult("r2", 1, "", "failed", false, false));
        RollbackResult result = rollback.rollback(change(), Set.of(1, 2));
        assertEquals(RollbackStatus.ROLLBACK_FAILED, result.getStatus());
        assertTrue(result.getFailures().size() >= 1);
    }

    private ChangeRequest change() {
        return ChangeRequest.builder()
                .id("c1")
                .rollbackSteps(List.of(
                        ChangeStep.builder().id("r1").seq(1).command("systemctl start nginx").build(),
                        ChangeStep.builder().id("r2").seq(2).command("rm -f /tmp/x").build()))
                .build();
    }
}