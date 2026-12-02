package com.shiyi.domain.change.model.valobj;

public enum ChangeStatus {

    DRAFT,
    RISK_ASSESSED,
    PENDING_APPROVAL,
    APPROVED,
    REJECTED,
    EXPIRED,
    CANCELLED,
    EXECUTING,
    VERIFYING,
    COMPLETED,
    FAILED,
    ROLLING_BACK,
    ROLLED_BACK,
    ROLLBACK_FAILED;

    public boolean isTerminal() {
        return this == COMPLETED || this == FAILED || this == REJECTED || this == EXPIRED
                || this == CANCELLED || this == ROLLED_BACK;
    }
}