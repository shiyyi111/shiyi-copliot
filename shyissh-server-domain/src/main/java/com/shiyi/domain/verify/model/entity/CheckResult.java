package com.shiyi.domain.verify.model.entity;

import com.shiyi.domain.verify.model.valobj.VerificationStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class CheckResult {

    private String checkId;

    private VerificationStatus status;

    private String expected;

    private String actual;

    private String message;
}