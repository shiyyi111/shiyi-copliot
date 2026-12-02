package com.shiyi.domain.task.model.entity;

import com.shiyi.domain.evidence.model.entity.Evidence;
import com.shiyi.domain.task.model.valobj.TaskStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * 任务聚合根。
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class Task {

    private String id;

    private String sessionId;

    private String userId;

    private String input;

    /** 执行变更时使用的终端会话；诊断阶段由调用方传入，变更执行复用同一会话。 */
    private String terminalSessionId;

    /** 入口 Agent 名称（yml agents[].name），为空用默认 Agent。 */
    private String agentName;

    private TaskContract contract;

    private TaskStatus status;

    @Builder.Default
    private List<Evidence> evidence = new ArrayList<>();

    private String diagnosis;

    private String changeId;

    private String reportId;

    private Date createdAt;

    private Date updatedAt;

    public void transition(TaskStatus target) {
        if (status == null) {
            throw new IllegalStateException("task status is null");
        }
        if (!status.canTransitionTo(target)) {
            throw new IllegalStateException("illegal task transition: " + status + " -> " + target);
        }
        this.status = target;
        this.updatedAt = new Date();
    }
}