package com.shiyi.domain.verify.model.entity;

import com.shiyi.domain.verify.model.valobj.VerificationStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class VerificationResult {

    private String changeId;

    private VerificationStatus status;

    @Builder.Default
    private List<CheckResult> details = new ArrayList<>();
}