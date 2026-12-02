package com.shiyi.infrastructure.dao.po;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class AgentTaskPO {

    private String id;

    private String sessionId;

    private String userId;

    private String input;

    private String terminalSessionId;

    private String agentName;

    private String contractJson;

    private String action;

    private String target;

    private String risk;

    private String status;

    private String diagnosis;

    private String changeId;

    private String reportId;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}