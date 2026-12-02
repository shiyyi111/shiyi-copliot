package com.shiyi.domain.change.adapter;

import com.shiyi.domain.change.model.entity.ChangeRequest;
import com.shiyi.domain.change.model.entity.ChangeStep;
import com.shiyi.domain.execute.model.entity.ExecResult;
import com.shiyi.domain.verify.model.entity.VerificationResult;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 内存变更仓储：单测/本地演示用；生产用 CopilotJdbcRepository。
 */
public class InMemoryChangeRepository implements ChangeRepository {

    private final Map<String, ChangeRequest> changes = new ConcurrentHashMap<>();

    private final Map<String, Set<Integer>> executed = new ConcurrentHashMap<>();

    @Override
    public void save(ChangeRequest change) {
        if (change != null && change.getId() != null) {
            changes.put(change.getId(), change);
        }
    }

    @Override
    public ChangeRequest findById(String id) {
        return changes.get(id);
    }

    @Override
    public ChangeRequest findByTask(String taskId) {
        return changes.values().stream()
                .filter(change -> taskId != null && taskId.equals(change.getTaskId()))
                .max(java.util.Comparator.comparing(ChangeRequest::getCreatedAt,
                        java.util.Comparator.nullsLast(java.util.Comparator.naturalOrder())))
                .orElse(null);
    }

    @Override
    public void updateStepResult(String changeId, ChangeStep step, ExecResult result) {
        if (changeId == null || step == null || result == null) {
            return;
        }
        executed.computeIfAbsent(changeId, key -> ConcurrentHashMap.newKeySet()).add(step.getSeq());
    }

    @Override
    public Set<Integer> listExecutedSeqs(String changeId) {
        return new HashSet<>(executed.getOrDefault(changeId, Set.of()));
    }

    @Override
    public void saveVerification(VerificationResult result) {
        // 内存实现不持久化验证结果；报告仍会带上本次结果
    }
}