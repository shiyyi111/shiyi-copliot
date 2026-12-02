package com.shiyi.api.dto.agent;

import lombok.Data;

/**
 * 统一 Agent 入口请求：用户只提交消息，不再选择“对话/任务”。
 */
@Data
public class AgentMessageRequest {

    private String userId;

    private String sessionId;

    private String message;

    private String terminalSessionId;

    private String agentName;

    /** 可选：续查/审批上下文，不是路由模式。 */
    private String taskId;
}