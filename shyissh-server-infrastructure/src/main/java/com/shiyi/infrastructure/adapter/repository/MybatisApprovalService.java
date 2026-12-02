package com.shiyi.infrastructure.adapter.repository;

import com.shiyi.domain.approval.model.entity.ApprovalRequest;
import com.shiyi.domain.approval.model.valobj.ApprovalDecision;
import com.shiyi.domain.approval.model.valobj.ApprovalStatus;
import com.shiyi.domain.approval.service.ApprovalService;
import com.shiyi.infrastructure.dao.IApprovalRequestDao;
import com.shiyi.infrastructure.dao.po.ApprovalRequestPO;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;
import java.util.UUID;

/**
 * MySQL 整单审批仓储实现。
 */
public class MybatisApprovalService implements ApprovalService {

    private final IApprovalRequestDao dao;

    public MybatisApprovalService(IApprovalRequestDao dao) {
        this.dao = dao;
    }

    @Override
    public ApprovalRequest request(String taskId, String changeId, String userId,
                                   String planHash, Date expiresAt) {
        ApprovalRequest request = ApprovalRequest.builder()
                .id(UUID.randomUUID().toString())
                .taskId(taskId)
                .changeId(changeId)
                .userId(userId)
                .planHash(planHash)
                .status(ApprovalStatus.PENDING)
                .createdAt(new Date())
                .expiresAt(expiresAt)
                .build();
        dao.insert(ApprovalRequestPO.builder()
                .id(request.getId())
                .taskId(taskId)
                .changeId(changeId)
                .userId(userId)
                .planHash(planHash)
                .status(ApprovalStatus.PENDING.name())
                .decision("")
                .expiresAt(toLocalDateTime(expiresAt))
                .decidedBy("")
                .createdAt(toLocalDateTime(request.getCreatedAt()))
                .build());
        return request;
    }

    @Override
    public ApprovalRequest get(String approvalId) {
        ApprovalRequestPO po = dao.queryById(approvalId);
        if (po == null) {
            throw new IllegalArgumentException("APPROVAL_NOT_FOUND: " + approvalId);
        }
        return toEntity(po);
    }

    @Override
    public boolean isTaskAllowed(String taskId) {
        return taskId != null && !taskId.isBlank() && dao.countAllowedByTask(taskId) > 0;
    }

    @Override
    public boolean isSessionAllowed(String sessionId) {
        return sessionId != null && !sessionId.isBlank() && dao.countAllowedBySession(sessionId) > 0;
    }

    @Override
    public ApprovalRequest decide(String approvalId, String userId,
                                  ApprovalDecision decision, String newPlanHash) {
        ApprovalRequest request = get(approvalId);
        if (request.getStatus() != ApprovalStatus.PENDING) {
            return request;
        }
        if (request.getExpiresAt() != null && request.getExpiresAt().before(new Date())) {
            dao.markExpired(approvalId);
            request.setStatus(ApprovalStatus.EXPIRED);
            return request;
        }
        if (userId == null || !userId.equals(request.getUserId())) {
            throw new SecurityException("APPROVAL_FORBIDDEN");
        }

        ApprovalStatus status;
        String planHash = request.getPlanHash();
        switch (decision) {
            case APPROVE -> status = ApprovalStatus.APPROVED;
            case REJECT -> status = ApprovalStatus.REJECTED;
            case ALLOW_SESSION -> status = ApprovalStatus.APPROVED;
            case CANCEL -> status = ApprovalStatus.CANCELLED;
            case EDIT -> {
                if (newPlanHash == null || newPlanHash.isBlank()) {
                    throw new IllegalArgumentException("EDITED planHash is blank");
                }
                status = ApprovalStatus.EDITED;
                planHash = newPlanHash;
            }
            default -> throw new IllegalStateException("unknown decision: " + decision);
        }

        int rows = dao.updateDecision(approvalId, status.name(), decision.name(), planHash,
                LocalDateTime.now(), userId);
        if (rows == 0) {
            return get(approvalId);
        }
        request.setStatus(status);
        request.setPlanHash(planHash);
        request.setDecidedBy(userId);
        request.setDecidedAt(new Date());
        return request;
    }

    private ApprovalRequest toEntity(ApprovalRequestPO po) {
        return ApprovalRequest.builder()
                .id(po.getId())
                .taskId(po.getTaskId())
                .changeId(po.getChangeId())
                .userId(po.getUserId())
                .planHash(po.getPlanHash())
                .status(ApprovalStatus.valueOf(po.getStatus()))
                .createdAt(toDate(po.getCreatedAt()))
                .expiresAt(toDate(po.getExpiresAt()))
                .decidedAt(toDate(po.getDecidedAt()))
                .decidedBy(po.getDecidedBy())
                .build();
    }

    private LocalDateTime toLocalDateTime(Date date) {
        return date == null ? null : LocalDateTime.ofInstant(date.toInstant(), ZoneId.systemDefault());
    }

    private Date toDate(LocalDateTime time) {
        return time == null ? null : Date.from(time.atZone(ZoneId.systemDefault()).toInstant());
    }
}