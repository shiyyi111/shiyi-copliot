package com.shiyi.test.copilot;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.junit4.SpringRunner;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.junit.Assert.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * HTTP E2E：任务、审批、报告 8 条。
 */
@RunWith(SpringRunner.class)
@SpringBootTest(properties = {
        "app.copilot.store=memory",
        "app.redis.enabled=false",
        "app.agent.checkpoint.enabled=false",
        "app.security.api-key=test-key"
})
@AutoConfigureMockMvc
public class CopilotApiE2ETest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    public void e2e01_create_task() throws Exception {
        JsonNode node = createTask("磁盘满了");
        assertTrue(node.get("status").asText().equals("CREATED"));
    }

    @Test
    public void e2e02_empty_input_rejected() throws Exception {
        String body = "{\"userId\":\"u1\",\"sessionId\":\"s-" + UUID.randomUUID() + "\",\"input\":\" \"}";
        mvc.perform(post("/api/tasks").header("X-Api-Key", "test-key").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
    }

    @Test
    public void e2e03_get_task() throws Exception {
        JsonNode created = createTask("nginx 502");
        mvc.perform(get("/api/tasks/" + created.get("id").asText()).header("X-Api-Key", "test-key"))
                .andExpect(status().isOk());
    }

    @Test
    public void e2e04_report() throws Exception {
        JsonNode created = createTask("磁盘满了");
        MvcResult result = mvc.perform(get("/api/tasks/" + created.get("id").asText() + "/report").header("X-Api-Key", "test-key"))
                .andExpect(status().isOk()).andReturn();
        String body = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertTrue(body.contains("markdown"));
    }

    @Test
    public void e2e05_manual_approval_create_is_closed() throws Exception {
        // 审批单只能由任务工作流内部创建，外部入口不再提供手工创建。
        mvc.perform(post("/api/approvals")
                        .header("X-Api-Key", "test-key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"taskId\":\"t1\",\"changeId\":\"c1\",\"userId\":\"u1\",\"planHash\":\"h1\"}"))
                .andExpect(status().is4xxClientError());
    }

    private JsonNode createTask(String input) throws Exception {
        String sessionId = "s-" + UUID.randomUUID();
        String body = objectMapper.writeValueAsString(
                java.util.Map.of("userId", "u1", "sessionId", sessionId, "input", input));
        MvcResult result = mvc.perform(post("/api/tasks").header("X-Api-Key", "test-key")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }
}