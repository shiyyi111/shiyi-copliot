package com.shiyi.domain.change.model.entity;

import com.shiyi.domain.change.model.valobj.ChangeStatus;
import com.shiyi.domain.change.model.valobj.RiskLevel;
import com.shiyi.domain.verify.model.entity.VerificationPlan;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ChangeRequest {

    private String id;

    private String taskId;

    private String target;

    private String action;

    private RiskLevel risk;

    @Builder.Default
    private List<ChangeStep> steps = new ArrayList<>();

    @Builder.Default
    private List<String> impact = new ArrayList<>();

    @Builder.Default
    private List<ChangeStep> rollbackSteps = new ArrayList<>();

    private VerificationPlan verification;

    private String planHash;

    private ChangeStatus status;

    private String approvalId;

    private Date expiresAt;

    private Date createdAt;

    private Date updatedAt;
}