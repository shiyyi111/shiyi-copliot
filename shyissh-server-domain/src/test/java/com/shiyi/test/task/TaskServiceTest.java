package com.shiyi.test.task;

import com.shiyi.domain.task.model.entity.Task;
import com.shiyi.domain.task.model.valobj.TaskStatus;
import com.shiyi.domain.task.service.impl.InMemoryTaskService;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

/**
 * T-TASK-001 / 002 / 004 / 006 / 007。
 */
public class TaskServiceTest {

    private final InMemoryTaskService service = new InMemoryTaskService();

    @Test
    public void should_create_task_when_input_valid() {
        Task task = service.create("u1", "s1", "磁盘满了");
        assertNotNull(task.getId());
        assertEquals(TaskStatus.CREATED, task.getStatus());
    }

    @Test(expected = IllegalArgumentException.class)
    public void should_reject_blank_input() {
        service.create("u1", "s1", " ");
    }

    @Test(expected = IllegalStateException.class)
    public void should_reject_concurrent_task_in_same_session() {
        service.create("u1", "s1", "first");
        service.create("u1", "s1", "second");
    }

    @Test
    public void should_cancel_created_task() {
        Task task = service.create("u1", "s1", "磁盘满了");
        service.cancel(task.getId(), "u1");
        assertEquals(TaskStatus.CANCELLED, task.getStatus());
    }

    @Test(expected = IllegalStateException.class)
    public void should_reject_cancel_after_execution() {
        Task task = service.create("u1", "s1", "重启 nginx");
        service.transition(task.getId(), TaskStatus.DIAGNOSING);
        service.transition(task.getId(), TaskStatus.DIAGNOSED);
        service.transition(task.getId(), TaskStatus.CHANGE_DRAFTED);
        service.transition(task.getId(), TaskStatus.PENDING_APPROVAL);
        service.transition(task.getId(), TaskStatus.EXECUTING);
        service.cancel(task.getId(), "u1");
    }

    @Test(expected = IllegalStateException.class)
    public void should_reject_illegal_transition() {
        Task task = service.create("u1", "s1", "磁盘满了");
        service.transition(task.getId(), TaskStatus.COMPLETED);
    }
}