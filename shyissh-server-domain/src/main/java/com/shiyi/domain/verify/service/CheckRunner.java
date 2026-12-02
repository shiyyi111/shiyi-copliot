package com.shiyi.domain.verify.service;

import com.shiyi.domain.verify.model.entity.CheckResult;
import com.shiyi.domain.verify.model.entity.VerificationCheck;

public interface CheckRunner {

    CheckResult run(VerificationCheck check);
}