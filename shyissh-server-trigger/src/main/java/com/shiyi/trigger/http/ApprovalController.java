package com.shiyi.trigger.http;

import com.shiyi.api.dto.approval.ApprovalDecisionRequest;
import com.shiyi.api.dto.approval.ApprovalResponse;
import com.shiyi.domain.approval.model.entity.ApprovalRequest;
import com.shiyi.domain.approval.model.valobj.ApprovalDecision;
import com.shiyi.domain.approval.service.ApprovalService;
import com.shiyi.domain.event.model.valobj.TaskEventType;
import com.shiyi.domain.event.service.TaskEventService;
import com.shiyi.domain.task.model.entity.Task;
import com.shiyi.domain.task.service.TaskService;
import com.shiyi.domain.workflow.TaskWorkflowService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/approvals")
public class ApprovalController {

    private final ApprovalService approvalService;
    private final TaskEventService taskEventService;
    private final TaskWorkflowService workflowService;
    private final TaskService taskService;

    public ApprovalController(ApprovalService approvalService, TaskEventService taskEventService,
                              TaskWorkflowService workflowService, TaskService taskService) {
        this.approvalService = approvalService;
        this.taskEventService = taskEventService;
        this.workflowService = workflowService;
        this.taskService = taskService;
    }

    @PostMapping("/{approvalId}/decide")
    public ApprovalResponse decide(@PathVariable String approvalId,
                                   @RequestBody ApprovalDecisionRequest request) {
        ApprovalRequest before = approvalService.get(approvalId);
        assertOwner(before, request == null ? null : request.getUserId());
        // 重复批准/已过期：不再触发执行，直接把最新状态返回给调用方
        if (before.getStatus() != com.shiyi.domain.approval.model.valobj.ApprovalStatus.PENDING) {
            // 过期单需要收口（生成失败报告）；已批准/已拒绝的单不再执行，保证重复决策幂等
            if (before.getStatus() == com.shiyi.domain.approval.model.valobj.ApprovalStatus.EXPIRED) {
                workflowService.onApprovalClosed(approvalId);
            }
            return toResponse(before);
        }
        ApprovalDecision decision = ApprovalDecision.valueOf(
                request.getDecision() == null ? "" : request.getDecision().toUpperCase());
        ApprovalRequest result;
        if (decision == ApprovalDecision.EDIT) {
            // EDIT 必须带新计划：重新校验、风险评级、planHash，再写回审批单
            result = workflowService.editPlan(approvalId, request.getEditedPlanJson(),
                    request.getUserId());
        } else {
            result = approvalService.decide(
                    approvalId, request.getUserId(), decision, request.getNewPlanHash());
        }
        appendEvent(result);
        // 批准/编辑 → 异步执行；拒绝/取消/过期 → 工作流收口并出报告
        workflowService.onApprovalDecided(approvalId);
        return toResponse(result);
    }

    private void assertOwner(ApprovalRequest approval, String userId) {
        if (userId == null || userId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "审批人不能为空");
        }
        Task task = taskService.get(approval.getTaskId());
        if (task.getUserId() == null || task.getUserId().isBlank()
                || !task.getUserId().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "无权处理该审批单");
        }
    }

    private void appendEvent(ApprovalRequest result) {
        TaskEventType type = switch (result.getStatus()) {
            case APPROVED -> TaskEventType.APPROVED;
            case REJECTED -> TaskEventType.REJECTED;
            case EXPIRED -> TaskEventType.EXPIRED;
            case CANCELLED -> TaskEventType.CANCELLED;
            default -> TaskEventType.MILESTONE;
        };
        taskEventService.append(result.getTaskId(), type,
                "{\"approvalId\":\"" + result.getId() + "\"}");
    }

    private ApprovalResponse toResponse(ApprovalRequest result) {
        return ApprovalResponse.builder()
                .id(result.getId())
                .taskId(result.getTaskId())
                .changeId(result.getChangeId())
                .status(result.getStatus() == null ? "" : result.getStatus().name())
                .planHash(result.getPlanHash())
                .build();
    }
}