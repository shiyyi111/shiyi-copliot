package com.shiyi.domain.approval.service;

import com.shiyi.domain.approval.model.entity.ApprovalRequest;
import com.shiyi.domain.approval.model.valobj.ApprovalDecision;

import java.util.Date;

public interface ApprovalService {

    ApprovalRequest request(String taskId, String changeId, String userId, String planHash, Date expiresAt);

    ApprovalRequest decide(String approvalId, String userId, ApprovalDecision decision, String newPlanHash);

    ApprovalRequest get(String approvalId);

    /**
     * 本任务是否已通过 ALLOW_SESSION 放行。
     * <p>默认 false；内存/MySQL 实现各自查询。工作流在创建下一张审批单前用它决定是否免审。
     */
    default boolean isTaskAllowed(String taskId) {
        return false;
    }

    /** 本会话是否已通过 ALLOW_SESSION 放行；生产实现按 session 查审批表。 */
    default boolean isSessionAllowed(String sessionId) {
        return false;
    }
}