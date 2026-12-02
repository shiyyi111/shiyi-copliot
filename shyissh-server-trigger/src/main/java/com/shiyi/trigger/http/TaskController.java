package com.shiyi.trigger.http;

import com.shiyi.api.dto.task.CreateTaskRequest;
import com.shiyi.api.dto.task.TaskResponse;
import com.shiyi.domain.task.model.entity.Task;
import com.shiyi.domain.task.service.TaskService;
import com.shiyi.domain.workflow.TaskWorkflowService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/tasks")
public class TaskController {

    private final TaskService taskService;

    private final TaskWorkflowService workflowService;

    public TaskController(TaskService taskService, TaskWorkflowService workflowService) {
        this.taskService = taskService;
        this.workflowService = workflowService;
    }

    @PostMapping
    public TaskResponse create(@RequestBody CreateTaskRequest request) {
        Task task = taskService.create(request.getUserId(), request.getSessionId(), request.getInput(),
                request.getTerminalSessionId(), request.getAgentName());
        // 创建即启动诊断；审批跨小时，不能把整条流程阻塞在 HTTP 请求里
        workflowService.start(task.getId());
        return toResponse(task);
    }

    @GetMapping("/{taskId}")
    public TaskResponse get(@PathVariable String taskId) {
        return toResponse(taskService.get(taskId));
    }

    @PostMapping("/{taskId}/cancel")
    public TaskResponse cancel(@PathVariable String taskId,
                               @RequestParam(required = false) String userId) {
        taskService.cancel(taskId, userId);
        return toResponse(taskService.get(taskId));
    }

    /**
     * 诊断不完整时继续一次；最多续查一次，补不齐就停在诊断不完整。
     */
    @PostMapping("/{taskId}/continue-diagnosis")
    public TaskResponse continueDiagnosis(@PathVariable String taskId) {
        workflowService.continueDiagnosis(taskId);
        return toResponse(taskService.get(taskId));
    }

    private TaskResponse toResponse(Task task) {
        return TaskResponse.builder()
                .id(task.getId())
                .sessionId(task.getSessionId())
                .status(task.getStatus() == null ? "" : task.getStatus().name())
                .input(task.getInput())
                .diagnosis(task.getDiagnosis())
                .changeId(task.getChangeId())
                .reportId(task.getReportId())
                .terminalSessionId(task.getTerminalSessionId())
                .build();
    }
}