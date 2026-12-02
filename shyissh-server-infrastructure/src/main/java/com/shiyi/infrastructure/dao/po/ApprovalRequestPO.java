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
public class ApprovalRequestPO {

    private String id;

    private String taskId;

    private String changeId;

    private String userId;

    private String planHash;

    private String status;

    private String decision;

    private LocalDateTime expiresAt;

    private LocalDateTime decidedAt;

    private String decidedBy;

    private LocalDateTime createdAt;
}