package com.shiyi.api.dto.approval;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class ApprovalResponse {

    private String id;

    private String taskId;

    private String changeId;

    private String status;

    private String planHash;
}