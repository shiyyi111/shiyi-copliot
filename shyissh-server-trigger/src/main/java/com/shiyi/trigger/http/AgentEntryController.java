package com.shiyi.trigger.http;

import com.shiyi.api.dto.agent.AgentMessageRequest;
import com.shiyi.api.dto.agent.AgentRouteResponse;
import com.shiyi.domain.agent.service.route.AgentRoute;
import com.shiyi.domain.agent.service.route.RequestRouter;
import com.shiyi.domain.agent.service.route.RouteDecision;
import com.shiyi.domain.task.model.entity.Task;
import com.shiyi.domain.task.service.TaskService;
import com.shiyi.domain.workflow.TaskWorkflowService;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * 统一 Agent 入口：用户只发一句话，服务端决定走对话还是任务。
 * <p>
 * 这里不接收“模式”参数，避免调用方绕过路由；返回体告诉前端该订阅哪条流。
 * 原 /api/agent/graph/chat_stream 与 /api/tasks 保留为底层流接口。
 */
@RestController
@RequestMapping("/api/agent")
public class AgentEntryController {

    private static final Logger log = LoggerFactory.getLogger(AgentEntryController.class);

    private final RequestRouter requestRouter;

    private final TaskService taskService;

    private final TaskWorkflowService workflowService;

    public AgentEntryController(RequestRouter requestRouter,
                                TaskService taskService,
                                TaskWorkflowService workflowService) {
        this.requestRouter = requestRouter;
        this.taskService = taskService;
        this.workflowService = workflowService;
    }

    @PostMapping("/messages")
    public ResponseEntity<AgentRouteResponse> messages(@RequestBody AgentMessageRequest request,
                                                       HttpServletResponse response) {
        String sessionId = request.getSessionId();
        if (sessionId == null || sessionId.isBlank()) {
            sessionId = UUID.randomUUID().toString();
        }
        String userId = request.getUserId() == null ? "" : request.getUserId();
        RouteDecision decision = requestRouter.route(sessionId, userId, request.getMessage(), request.getTaskId());

        if (decision.route() == AgentRoute.CHAT) {
            response.setHeader("X-Agent-Route", "chat");
            return ResponseEntity.ok(AgentRouteResponse.builder()
                    .route("chat")
                    .sessionId(sessionId)
                    .streamUrl("/api/agent/graph/chat_stream")
                    .intent(decision.intent())
                    .confidence(decision.confidence())
                    .reason(decision.reason())
                    .build());
        }

        String taskId = decision.taskId();
        if (taskId == null || taskId.isBlank()) {
            try {
                Task task = taskService.create(userId, sessionId, request.getMessage(),
                        request.getTerminalSessionId(), request.getAgentName());
                taskId = task.getId();
                workflowService.start(taskId);
            } catch (Exception e) {
                log.warn("[entry] 创建任务失败 session={}: {}", sessionId, e.getMessage());
                response.setHeader("X-Agent-Route", "task");
                return ResponseEntity.status(HttpStatus.CONFLICT).body(AgentRouteResponse.builder()
                        .route("task")
                        .sessionId(sessionId)
                        .intent(decision.intent())
                        .confidence(decision.confidence())
                        .reason("任务创建失败：" + e.getMessage())
                        .build());
            }
        }

        response.setHeader("X-Agent-Route", "task");
        response.setHeader("X-Task-Id", taskId);
        return ResponseEntity.ok(AgentRouteResponse.builder()
                .route("task")
                .taskId(taskId)
                .sessionId(sessionId)
                .streamUrl("/api/tasks/" + taskId + "/stream")
                .intent(decision.intent())
                .confidence(decision.confidence())
                .reason(decision.reason())
                .build());
    }
}