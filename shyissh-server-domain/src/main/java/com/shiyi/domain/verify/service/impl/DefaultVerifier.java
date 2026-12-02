package com.shiyi.domain.verify.service.impl;

import com.shiyi.domain.verify.model.entity.CheckResult;
import com.shiyi.domain.verify.model.entity.VerificationCheck;
import com.shiyi.domain.verify.model.entity.VerificationPlan;
import com.shiyi.domain.verify.model.entity.VerificationResult;
import com.shiyi.domain.verify.model.valobj.VerificationStatus;
import com.shiyi.domain.verify.service.CheckRunner;
import com.shiyi.domain.verify.service.Verifier;

import java.util.ArrayList;
import java.util.List;

/**
 * 三态验证：任一 FAIL → FAIL；否则任一 UNKNOWN → UNKNOWN；否则 PASS。
 */
public class DefaultVerifier implements Verifier {

    private final CheckRunner runner;

    public DefaultVerifier(CheckRunner runner) {
        this.runner = runner;
    }

    @Override
    public VerificationResult verify(String changeId, VerificationPlan plan) {
        List<CheckResult> details = new ArrayList<>();
        if (plan == null || plan.getChecks() == null || plan.getChecks().isEmpty()) {
            return VerificationResult.builder()
                    .changeId(changeId)
                    .status(VerificationStatus.UNKNOWN)
                    .details(details)
                    .build();
        }
        boolean anyFail = false;
        boolean anyUnknown = false;
        for (VerificationCheck check : plan.getChecks()) {
            CheckResult result = runner.run(check);
            details.add(result);
            if (result.getStatus() == VerificationStatus.FAIL) {
                anyFail = true;
            } else if (result.getStatus() == VerificationStatus.UNKNOWN) {
                anyUnknown = true;
            }
        }
        VerificationStatus overall = anyFail
                ? VerificationStatus.FAIL
                : (anyUnknown ? VerificationStatus.UNKNOWN : VerificationStatus.PASS);
        return VerificationResult.builder()
                .changeId(changeId)
                .status(overall)
                .details(details)
                .build();
    }
}