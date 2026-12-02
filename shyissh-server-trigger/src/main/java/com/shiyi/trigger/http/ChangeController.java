package com.shiyi.trigger.http;

import com.shiyi.domain.change.adapter.ChangeRepository;
import com.shiyi.domain.change.model.entity.ChangeRequest;
import com.shiyi.domain.rollback.model.entity.RollbackResult;
import com.shiyi.domain.workflow.TaskWorkflowService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 变更单查询、模板创建、手工回滚。
 */
@RestController
@RequestMapping("/api/changes")
public class ChangeController {

    private final ChangeRepository changeRepository;

    private final TaskWorkflowService workflowService;

    public ChangeController(ChangeRepository changeRepository, TaskWorkflowService workflowService) {
        this.changeRepository = changeRepository;
        this.workflowService = workflowService;
    }

    @GetMapping("/{changeId}")
    public ChangeRequest get(@PathVariable String changeId) {
        return changeRepository.findById(changeId);
    }

    @GetMapping("/by-task/{taskId}")
    public ChangeRequest byTask(@PathVariable String taskId) {
        return changeRepository.findByTask(taskId);
    }

    @PostMapping("/{changeId}/rollback")
    public RollbackResult rollback(@PathVariable String changeId,
                                   @RequestParam(required = false) String userId) {
        return workflowService.manualRollback(changeId, userId);
    }

    @PostMapping("/from-template")
    public ChangeRequest fromTemplate(@RequestBody FromTemplateRequest request) {
        return workflowService.createFromTemplate(request.taskId(), request.templateId());
    }

    public record FromTemplateRequest(String taskId, String templateId) {
    }
}