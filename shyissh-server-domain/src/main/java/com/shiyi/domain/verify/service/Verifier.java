package com.shiyi.domain.verify.service;

import com.shiyi.domain.verify.model.entity.VerificationPlan;
import com.shiyi.domain.verify.model.entity.VerificationResult;

public interface Verifier {

    VerificationResult verify(String changeId, VerificationPlan plan);
}