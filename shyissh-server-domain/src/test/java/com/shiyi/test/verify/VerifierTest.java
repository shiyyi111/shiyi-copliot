package com.shiyi.test.verify;

import com.shiyi.domain.verify.model.entity.CheckResult;
import com.shiyi.domain.verify.model.entity.VerificationCheck;
import com.shiyi.domain.verify.model.entity.VerificationPlan;
import com.shiyi.domain.verify.model.entity.VerificationResult;
import com.shiyi.domain.verify.model.valobj.VerificationStatus;
import com.shiyi.domain.verify.service.impl.DefaultVerifier;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;

/**
 * T-VER-001~004。
 */
public class VerifierTest {

    @Test
    public void should_pass_when_all_pass() {
        DefaultVerifier verifier = new DefaultVerifier(check ->
                CheckResult.builder().checkId(check.getId()).status(VerificationStatus.PASS).build());
        assertEquals(VerificationStatus.PASS, verifier.verify("c1", plan()).getStatus());
    }

    @Test
    public void should_fail_when_any_fail() {
        DefaultVerifier verifier = new DefaultVerifier(check ->
                CheckResult.builder().checkId(check.getId()).status(VerificationStatus.FAIL).build());
        assertEquals(VerificationStatus.FAIL, verifier.verify("c1", plan()).getStatus());
    }

    @Test
    public void should_be_unknown_when_unknown_and_no_fail() {
        DefaultVerifier verifier = new DefaultVerifier(check ->
                CheckResult.builder().checkId(check.getId()).status(VerificationStatus.UNKNOWN).build());
        assertEquals(VerificationStatus.UNKNOWN, verifier.verify("c1", plan()).getStatus());
    }

    @Test
    public void should_be_unknown_when_plan_empty() {
        DefaultVerifier verifier = new DefaultVerifier(check ->
                CheckResult.builder().checkId(check.getId()).status(VerificationStatus.PASS).build());
        assertEquals(VerificationStatus.UNKNOWN,
                verifier.verify("c1", VerificationPlan.builder().build()).getStatus());
    }

    private VerificationPlan plan() {
        return VerificationPlan.builder()
                .checks(List.of(VerificationCheck.builder().id("c1").build(),
                        VerificationCheck.builder().id("c2").build()))
                .build();
    }
}