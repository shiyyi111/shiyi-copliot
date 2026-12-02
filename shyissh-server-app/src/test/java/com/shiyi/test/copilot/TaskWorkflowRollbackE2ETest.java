package com.shiyi.test.copilot;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shiyi.domain.agent.service.chat.GraphChatService;
import com.shiyi.domain.change.adapter.ChangeRepository;
import com.shiyi.domain.change.model.entity.ChangeRequest;
import com.shiyi.domain.change.model.entity.ChangeStep;
import com.shiyi.domain.execute.model.entity.ExecResult;
import com.shiyi.domain.execute.service.CommandExecutor;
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
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 变更失败 → 逆序回滚 → ROLLED_BACK 报告的 E2E。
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
public class TaskWorkflowRollbackE2ETest {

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

    @MockBean
    private CommandExecutor commandExecutor;

    @Test
    public void failedStepRollsBack() throws Exception {
        when(graphChatService.handleMessageStream(any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(reactor.core.publisher.Flux.just(
                        "{\"event\":\"done\",\"type\":\"done\",\"content\":\"需要重启服务\"}"));
        when(changePlanner.plan(any())).thenReturn(change());
        when(commandExecutor.execute(eq("step-1"), anyString(), any(), any()))
                .thenReturn(new ExecResult("step-1", 1, "", "boom", false, false));
        when(commandExecutor.execute(eq("rollback-1"), anyString(), any(), any()))
                .thenReturn(new ExecResult("rollback-1", 0, "rolled back", "", false, false));

        String taskId = createTask();
        Task pending = await(taskId, TaskStatus.PENDING_APPROVAL, 10_000);
        assertEquals(TaskStatus.PENDING_APPROVAL, pending.getStatus());

        ChangeRequest change = changeRepository.findByTask(taskId);
        assertNotNull(change);
        String body = objectMapper.writeValueAsString(Map.of("userId", "u1", "decision", "APPROVE"));
        mvc.perform(post("/api/approvals/" + change.getApprovalId() + "/decide")
                        .header("X-Api-Key", "test-key")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk());

        Task rolledBack = await(taskId, TaskStatus.ROLLED_BACK, 10_000);
        assertEquals(TaskStatus.ROLLED_BACK, rolledBack.getStatus());

        TaskReport report = reportRepository.findReportByTask(taskId);
        assertNotNull(report);
        assertTrue(report.getMarkdown().contains("## 回滚"));
        assertTrue(report.getMarkdown().contains("ROLLED_BACK"));
    }

    private String createTask() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "userId", "u1",
                "sessionId", "s-" + UUID.randomUUID(),
                "input", "重启服务"));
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
            if (task.getStatus() == target || task.getStatus().isTerminal()) {
                return task;
            }
            Thread.sleep(50);
        }
        return task;
    }

    private ChangeRequest change() {
        ChangeStep step = ChangeStep.builder()
                .id("step-1")
                .seq(1)
                .command("systemctl restart nginx")
                .description("重启 nginx")
                .build();
        ChangeStep rollback = ChangeStep.builder()
                .id("rollback-1")
                .seq(1)
                .command("echo rollback")
                .description("回滚")
                .build();
        VerificationCheck check = VerificationCheck.builder()
                .id("c1")
                .type(CheckType.COMMAND)
                .target("echo ok")
                .expected("ok")
                .timeoutMs(5000)
                .onFail(OnFail.ROLLBACK)
                .build();
        return ChangeRequest.builder()
                .id(UUID.randomUUID().toString())
                .target("test-host")
                .action("restart")
                .steps(List.of(step))
                .rollbackSteps(List.of(rollback))
                .verification(VerificationPlan.builder().checks(List.of(check)).build())
                .impact(List.of("nginx"))
                .build();
    }
}