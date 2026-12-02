package com.shiyi.domain.task.model.valobj;

/**
 * 任务状态机。
 * <p>
 * 只允许显式列出的迁移；终态不可再变。
 */
public enum TaskStatus {

    CREATED,
    DIAGNOSING,
    DIAGNOSIS_INCOMPLETE,
    DIAGNOSED,
    CHANGE_DRAFTED,
    PENDING_APPROVAL,
    EXECUTING,
    VERIFYING,
    COMPLETED,
    FAILED,
    ROLLED_BACK,
    CANCELLED;

    public boolean isTerminal() {
        return this == COMPLETED || this == ROLLED_BACK || this == CANCELLED;
    }

    public boolean canTransitionTo(TaskStatus target) {
        if (target == null || target == this || isTerminal()) {
            return false;
        }
        return switch (this) {
            case CREATED -> target == DIAGNOSING || target == FAILED || target == CANCELLED;
            case DIAGNOSING -> target == DIAGNOSED || target == DIAGNOSIS_INCOMPLETE
                    || target == FAILED || target == CANCELLED;
            case DIAGNOSIS_INCOMPLETE -> target == DIAGNOSING || target == COMPLETED
                    || target == FAILED || target == CANCELLED;
            case DIAGNOSED -> target == CHANGE_DRAFTED || target == COMPLETED || target == FAILED || target == CANCELLED;
            case CHANGE_DRAFTED -> target == PENDING_APPROVAL || target == EXECUTING
                    || target == FAILED || target == CANCELLED;
            case PENDING_APPROVAL -> target == EXECUTING || target == FAILED || target == CANCELLED;
            case EXECUTING -> target == VERIFYING || target == FAILED || target == ROLLED_BACK;
            case VERIFYING -> target == COMPLETED || target == FAILED || target == ROLLED_BACK;
            case FAILED -> target == ROLLED_BACK || target == CANCELLED;
            default -> false;
        };
    }
}