package com.shiyi.test.copilot;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shiyi.domain.agent.service.chat.GraphChatService;
import com.shiyi.domain.change.adapter.ChangeRepository;
import com.shiyi.domain.change.model.entity.ChangeRequest;
import com.shiyi.domain.change.model.entity.ChangeStep;
import com.shiyi.domain.report.adapter.TaskReportRepository;
import com.shiyi.domain.report.model.entity.TaskReport;
import com.shiyi.domain.task.model.entity.Task;
import com.shiyi.domain.task.model.valobj.TaskStatus;
import com.shiyi.domain.task.service.TaskService;
import com.shiyi.domain.verify.model.entity.VerificationCheck;
import com.shiyi.domain.verify.model.entity.VerificationPlan;
import com.shiyi.domain.verify.model.valobj.CheckType;
import com.shiyi.domain.verify.model.valobj.OnFail;
import com.shiyi.domain.workflow.ChangePlanner;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.junit4.SpringRunner;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * v1.2 完整变更闭环 E2E：
 * 创建任务 → 诊断（mock 图）→ 变更单（mock planner）→ 审批 → 执行（内存执行器）
 * → 验证 → 报告 → 完成。
 */
@RunWith(SpringRunner.class)
@SpringBootTest(properties = {
        "app.copilot.store=memory",
        "app.redis.enabled=false",
        "app.agent.checkpoint.enabled=false",
        "app.security.api-key=test-key",
        "app.execute.mode=memory",
        "app.rag.enabled=false"
})
@AutoConfigureMockMvc
public class TaskWorkflowE2ETest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private TaskService taskService;

    @Autowired
    private ChangeRepository changeRepository;

    @Autowired
    private TaskReportRepository reportRepository;

    @MockBean
    private GraphChatService graphChatService;

    @MockBean
    private ChangePlanner changePlanner;

    @Test
    public void fullChangeWorkflowCompletes() throws Exception {
        stubPlanner();
        String taskId = createTask();
        Task pending = await(taskId, TaskStatus.PENDING_APPROVAL, 10_000);
        assertEquals(TaskStatus.PENDING_APPROVAL, pending.getStatus());

        ChangeRequest change = changeRepository.findByTask(taskId);
        assertNotNull(change);
        assertNotNull(change.getApprovalId());

        String body = objectMapper.writeValueAsString(Map.of(
                "userId", "u1", "decision", "APPROVE"));
        mvc.perform(post("/api/approvals/" + change.getApprovalId() + "/decide")
                        .header("X-Api-Key", "test-key")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk());

        Task completed = await(taskId, TaskStatus.COMPLETED, 10_000);
        assertEquals(TaskStatus.COMPLETED, completed.getStatus());
        assertNotNull(completed.getReportId());

        TaskReport report = reportRepository.findReportByTask(taskId);
        assertNotNull(report);
        assertTrue(report.getMarkdown().contains("## 变更单"));
        assertTrue(report.getMarkdown().contains("## 验证"));
    }

    @Test
    public void editedPlanExecutes() throws Exception {
        stubPlanner();
        String taskId = createTask();
        Task pending = await(taskId, TaskStatus.PENDING_APPROVAL, 10_000);
        assertEquals(TaskStatus.PENDING_APPROVAL, pending.getStatus());

        ChangeRequest change = changeRepository.findByTask(taskId);
        assertNotNull(change);
        change.getSteps().get(0).setCommand("echo edited");
        String editedJson = objectMapper.writeValueAsString(change);
        String body = objectMapper.writeValueAsString(Map.of(
                "userId", "u1",
                "decision", "EDIT",
                "editedPlanJson", editedJson));
        mvc.perform(post("/api/approvals/" + change.getApprovalId() + "/decide")
                        .header("X-Api-Key", "test-key")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk());

        Task completed = await(taskId, TaskStatus.COMPLETED, 10_000);
        assertEquals(TaskStatus.COMPLETED, completed.getStatus());
        TaskReport report = reportRepository.findReportByTask(taskId);
        assertNotNull(report);
        assertTrue(report.getMarkdown().contains("echo edited"));
    }

    private void stubPlanner() {
        when(graphChatService.handleMessageStream(any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(reactor.core.publisher.Flux.just(
                        "{\"event\":\"done\",\"type\":\"done\",\"content\":\"磁盘已满，建议清理 /var/log\"}"));
        when(changePlanner.plan(any())).thenReturn(change());
    }

    private String createTask() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "userId", "u1",
                "sessionId", "s-" + UUID.randomUUID(),
                "input", "磁盘满了，帮我清理"));
        String response = mvc.perform(post("/api/tasks")
                        .header("X-Api-Key", "test-key")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        JsonNode node = objectMapper.readTree(response);
        return node.get("id").asText();
    }

    private Task await(String taskId, TaskStatus target, long timeoutMs) throws Exception {
        long deadline = System.currentTimeMillis() + timeoutMs;
        Task task = taskService.get(taskId);
        while (System.currentTimeMillis() < deadline) {
            task = taskService.get(taskId);
            if (task.getStatus() == target) {
                return task;
            }
            if (task.getStatus().isTerminal()) {
                return task;
            }
            Thread.sleep(50);
        }
        return task;
    }

    private ChangeRequest change() {
        ChangeStep step = ChangeStep.builder()
                .id(UUID.randomUUID().toString())
                .seq(1)
                .command("echo ok")
                .description("清理日志")
                .build();
        ChangeStep rollback = ChangeStep.builder()
                .id(UUID.randomUUID().toString())
                .seq(1)
                .command("echo rollback")
                .description("回滚")
                .build();
        VerificationCheck check = VerificationCheck.builder()
                .id("c-" + UUID.randomUUID())
                .type(CheckType.COMMAND)
                .target("echo ok")
                .expected("ok")
                .timeoutMs(5000)
                .onFail(OnFail.ROLLBACK)
                .build();
        return ChangeRequest.builder()
                .id(UUID.randomUUID().toString())
                .target("test-host")
                .action("cleanup")
                .steps(List.of(step))
                .rollbackSteps(List.of(rollback))
                .verification(VerificationPlan.builder().checks(List.of(check)).build())
                .impact(List.of("test"))
                .build();
    }
}