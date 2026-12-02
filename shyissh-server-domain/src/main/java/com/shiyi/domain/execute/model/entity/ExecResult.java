package com.shiyi.domain.execute.model.entity;

/**
 * 单步执行结果。
 */
public record ExecResult(
        String stepId,
        int exitCode,
        String stdout,
        String stderr,
        boolean timedOut,
        boolean skipped
) {

    public boolean success() {
        return !timedOut && !skipped && exitCode == 0;
    }
}