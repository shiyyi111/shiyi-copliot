package com.shiyi.domain.change.service;

import com.shiyi.domain.change.model.entity.ChangeRequest;
import com.shiyi.domain.change.model.entity.ChangeStep;
import com.shiyi.domain.verify.model.entity.VerificationCheck;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;

/**
 * 计划指纹：审批通过后执行前校验，防止计划被篡改。
 */
public final class ChangePlanHasher {

    private ChangePlanHasher() {
    }

    public static String hash(ChangeRequest change) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(canonical(change).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(bytes);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }

    static String canonical(ChangeRequest change) {
        StringBuilder sb = new StringBuilder();
        sb.append("target=").append(nvl(change.getTarget())).append('\n');
        sb.append("action=").append(nvl(change.getAction())).append('\n');
        appendSteps(sb, "step", change.getSteps());
        appendSteps(sb, "rollback", change.getRollbackSteps());
        if (change.getVerification() != null) {
            for (VerificationCheck check : safe(change.getVerification().getChecks())) {
                sb.append("check|").append(nvl(check.getId())).append('|')
                        .append(check.getType()).append('|')
                        .append(nvl(check.getTarget())).append('|')
                        .append(nvl(check.getExpected())).append('\n');
            }
        }
        return sb.toString();
    }

    private static void appendSteps(StringBuilder sb, String prefix, List<ChangeStep> steps) {
        for (ChangeStep step : safe(steps)) {
            sb.append(prefix).append('|').append(step.getSeq()).append('|')
                    .append(nvl(step.getCommand())).append('|')
                    .append(nvl(step.getDescription())).append('\n');
        }
    }

    private static <T> List<T> safe(List<T> list) {
        return list == null ? List.of() : list;
    }

    private static String nvl(String value) {
        return value == null ? "" : value.trim();
    }
}