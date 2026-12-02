package com.shiyi.api.dto.task;

import lombok.Data;

@Data
public class CreateTaskRequest {

    private String userId;

    private String sessionId;

    private String input;

    /** 已打开的 SSH 终端会话；变更执行阶段复用同一条会话。 */
    private String terminalSessionId;

    /** 入口 Agent 名称（yml agents[].name），为空用默认 Agent。 */
    private String agentName;
}