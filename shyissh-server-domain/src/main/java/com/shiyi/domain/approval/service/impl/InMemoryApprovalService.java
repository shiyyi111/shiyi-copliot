package com.shiyi.domain.approval.service.impl;

import com.shiyi.domain.approval.model.entity.ApprovalRequest;
import com.shiyi.domain.approval.model.valobj.ApprovalDecision;
import com.shiyi.domain.approval.model.valobj.ApprovalStatus;
import com.shiyi.domain.approval.service.ApprovalService;

import java.util.Date;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 内存实现：用于领域单测；生产替换为 MySQL 仓储。
 */
public class InMemoryApprovalService implements ApprovalService {

    private final Map<String, ApprovalRequest> store = new ConcurrentHashMap<>();
    private final Set<String> sessionAllowedTasks = ConcurrentHashMap.newKeySet();

    @Override
    public synchronized ApprovalRequest request(String taskId, String changeId, String userId,
                                                String planHash, Date expiresAt) {
        Date now = new Date();
        ApprovalRequest request = ApprovalRequest.builder()
                .id(UUID.randomUUID().toString())
                .taskId(taskId)
                .changeId(changeId)
                .userId(userId)
                .planHash(planHash)
                .status(ApprovalStatus.PENDING)
                .createdAt(now)
                .expiresAt(expiresAt)
                .build();
        store.put(request.getId(), request);
        return request;
    }

    @Override
    public synchronized ApprovalRequest decide(String approvalId, String userId,
                                               ApprovalDecision decision, String newPlanHash) {
        ApprovalRequest request = get(approvalId);
        if (request.getStatus() != ApprovalStatus.PENDING) {
            return request;
        }
        if (request.getExpiresAt() != null && request.getExpiresAt().before(new Date())) {
            request.setStatus(ApprovalStatus.EXPIRED);
            return request;
        }
        if (userId == null || !userId.equals(request.getUserId())) {
            throw new SecurityException("APPROVAL_FORBIDDEN");
        }
        switch (decision) {
            case APPROVE -> request.setStatus(ApprovalStatus.APPROVED);
            case REJECT -> request.setStatus(ApprovalStatus.REJECTED);
            case ALLOW_SESSION -> {
                request.setStatus(ApprovalStatus.APPROVED);
                sessionAllowedTasks.add(request.getTaskId());
            }
            case CANCEL -> request.setStatus(ApprovalStatus.CANCELLED);
            case EDIT -> {
                if (newPlanHash == null || newPlanHash.isBlank()) {
                    throw new IllegalArgumentException("EDITED planHash is blank");
                }
                request.setStatus(ApprovalStatus.EDITED);
                request.setPlanHash(newPlanHash);
            }
            default -> throw new IllegalStateException("unknown decision: " + decision);
        }
        request.setDecidedBy(userId);
        request.setDecidedAt(new Date());
        return request;
    }

    @Override
    public ApprovalRequest get(String approvalId) {
        ApprovalRequest request = store.get(approvalId);
        if (request == null) {
            throw new IllegalArgumentException("APPROVAL_NOT_FOUND: " + approvalId);
        }
        return request;
    }

    public boolean isSessionAllowed(String taskId) {
        return sessionAllowedTasks.contains(taskId);
    }

    @Override
    public boolean isTaskAllowed(String taskId) {
        return sessionAllowedTasks.contains(taskId);
    }
}