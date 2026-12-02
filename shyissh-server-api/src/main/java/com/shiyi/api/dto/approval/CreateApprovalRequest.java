package com.shiyi.api.dto.approval;

import lombok.Data;

@Data
public class CreateApprovalRequest {

    private String taskId;

    private String changeId;

    private String userId;

    private String planHash;

    private long expiresInSeconds = 600;
}