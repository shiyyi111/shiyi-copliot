package com.shiyi.test.task;

import com.shiyi.domain.task.model.valobj.TaskStatus;
import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * T-TASK-003 / T-TASK-008：任务状态机。
 */
public class TaskStatusTest {

    @Test
    public void should_allow_diagnose_flow() {
        assertTrue(TaskStatus.CREATED.canTransitionTo(TaskStatus.DIAGNOSING));
        assertTrue(TaskStatus.DIAGNOSING.canTransitionTo(TaskStatus.DIAGNOSED));
        assertTrue(TaskStatus.DIAGNOSED.canTransitionTo(TaskStatus.CHANGE_DRAFTED));
        assertTrue(TaskStatus.CHANGE_DRAFTED.canTransitionTo(TaskStatus.PENDING_APPROVAL));
        assertTrue(TaskStatus.PENDING_APPROVAL.canTransitionTo(TaskStatus.EXECUTING));
        assertTrue(TaskStatus.EXECUTING.canTransitionTo(TaskStatus.VERIFYING));
        assertTrue(TaskStatus.VERIFYING.canTransitionTo(TaskStatus.COMPLETED));
    }

    @Test
    public void should_allow_no_change_flow() {
        assertTrue(TaskStatus.DIAGNOSED.canTransitionTo(TaskStatus.COMPLETED));
    }

    @Test
    public void should_allow_incomplete_diagnosis_flow() {
        assertTrue(TaskStatus.DIAGNOSING.canTransitionTo(TaskStatus.DIAGNOSIS_INCOMPLETE));
        assertTrue(TaskStatus.DIAGNOSIS_INCOMPLETE.canTransitionTo(TaskStatus.DIAGNOSING));
        assertTrue(TaskStatus.DIAGNOSIS_INCOMPLETE.canTransitionTo(TaskStatus.COMPLETED));
        assertFalse(TaskStatus.DIAGNOSIS_INCOMPLETE.canTransitionTo(TaskStatus.CHANGE_DRAFTED));
    }

    @Test
    public void should_reject_illegal_jump() {
        assertFalse(TaskStatus.CREATED.canTransitionTo(TaskStatus.COMPLETED));
        assertFalse(TaskStatus.CREATED.canTransitionTo(TaskStatus.EXECUTING));
        assertFalse(TaskStatus.DIAGNOSING.canTransitionTo(TaskStatus.PENDING_APPROVAL));
    }

    @Test
    public void should_reject_transition_from_terminal() {
        assertTrue(TaskStatus.COMPLETED.isTerminal());
        assertTrue(TaskStatus.ROLLED_BACK.isTerminal());
        assertTrue(TaskStatus.CANCELLED.isTerminal());
        assertFalse(TaskStatus.COMPLETED.canTransitionTo(TaskStatus.DIAGNOSING));
        assertFalse(TaskStatus.CANCELLED.canTransitionTo(TaskStatus.DIAGNOSING));
    }
}