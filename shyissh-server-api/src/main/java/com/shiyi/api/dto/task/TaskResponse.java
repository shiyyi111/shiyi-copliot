package com.shiyi.api.dto.task;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class TaskResponse {

    private String id;

    private String sessionId;

    private String status;

    private String input;

    private String diagnosis;

    private String changeId;

    private String reportId;

    private String terminalSessionId;
}