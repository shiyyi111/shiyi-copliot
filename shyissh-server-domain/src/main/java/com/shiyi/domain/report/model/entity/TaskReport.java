package com.shiyi.domain.report.model.entity;

import com.shiyi.domain.evidence.model.entity.Evidence;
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
public class TaskReport {

    private String id;

    private String taskId;

    private String symptom;

    private String rootCause;

    private String conclusion;

    @Builder.Default
    private List<Evidence> evidence = new ArrayList<>();

    private String changeSummary;

    private String verificationSummary;

    private String rollbackSummary;

    private String markdown;

    private Date createdAt;
}