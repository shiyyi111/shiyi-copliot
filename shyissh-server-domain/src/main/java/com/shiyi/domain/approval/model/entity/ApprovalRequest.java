package com.shiyi.domain.approval.model.entity;

import com.shiyi.domain.approval.model.valobj.ApprovalStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Date;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ApprovalRequest {

    private String id;

    private String taskId;

    private String changeId;

    private String userId;

    private String planHash;

    private ApprovalStatus status;

    private Date createdAt;

    private Date expiresAt;

    private Date decidedAt;

    private String decidedBy;
}