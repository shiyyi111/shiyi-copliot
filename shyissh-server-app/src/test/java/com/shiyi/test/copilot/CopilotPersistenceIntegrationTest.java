package com.shiyi.test.copilot;

import com.shiyi.domain.approval.model.entity.ApprovalRequest;
import com.shiyi.domain.approval.model.valobj.ApprovalDecision;
import com.shiyi.domain.approval.model.valobj.ApprovalStatus;
import com.shiyi.domain.approval.service.ApprovalService;
import com.shiyi.domain.event.model.entity.TaskEvent;
import com.shiyi.domain.event.model.valobj.TaskEventType;
import com.shiyi.domain.event.service.TaskEventService;
import com.shiyi.domain.report.adapter.TaskReportRepository;
import com.shiyi.domain.report.model.entity.TaskReport;
import com.shiyi.domain.task.model.entity.Task;
import com.shiyi.domain.task.model.valobj.TaskStatus;
import com.shiyi.domain.task.service.TaskService;
import jakarta.annotation.Resource;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit4.SpringRunner;

import java.util.Date;
import java.util.List;
import java.util.UUID;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * MySQL 集成测试：验证 v1.2 核心对象真的落库。
 * <p>
 * 运行条件：MySQL 可连、已执行 copilot-v1.2.sql、DB_PASSWORD 已设置。
 */
@RunWith(SpringRunner.class)
@SpringBootTest(properties = {
        "app.copilot.store=mysql",
        "app.redis.enabled=false"
})
public class CopilotPersistenceIntegrationTest {

    @Resource
    private TaskService taskService;

    @Resource
    private ApprovalService approvalService;

    @Resource
    private TaskEventService taskEventService;

    @Resource
    private TaskReportRepository taskReportRepository;

    @Test
    public void should_persist_task_approval_event_and_report() {
        String sessionId = "it-session-" + UUID.randomUUID();
        Task task = taskService.create("it-user", sessionId, "磁盘满了");
        assertNotNull(task.getId());

        Task loaded = taskService.get(task.getId());
        assertEquals(TaskStatus.CREATED, loaded.getStatus());

        ApprovalRequest approval = approvalService.request(
                task.getId(), "it-change", "it-user", "plan-hash",
                new Date(System.currentTimeMillis() + 60_000));
        ApprovalRequest decided = approvalService.decide(
                approval.getId(), "it-user", ApprovalDecision.APPROVE, null);
        assertEquals(ApprovalStatus.APPROVED, decided.getStatus());

        TaskEvent event = taskEventService.append(
                task.getId(), TaskEventType.CREATED, "{\"source\":\"it\"}");
        List<TaskEvent> events = taskEventService.list(task.getId());
        assertTrue(events.size() >= 1);
        assertTrue(events.stream().anyMatch(e -> e.getId().equals(event.getId())));

        TaskReport report = TaskReport.builder()
                .taskId(task.getId())
                .markdown("# integration report")
                .createdAt(new Date())
                .build();
        taskReportRepository.save(report);
        assertNotNull(taskReportRepository.findReportByTask(task.getId()));
    }
}