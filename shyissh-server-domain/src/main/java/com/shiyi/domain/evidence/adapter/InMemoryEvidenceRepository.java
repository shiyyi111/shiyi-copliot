package com.shiyi.domain.evidence.adapter;

import com.shiyi.domain.evidence.model.entity.Evidence;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * 内存证据仓储：单测/本地演示用。
 */
public class InMemoryEvidenceRepository implements EvidenceRepository {

    private final Map<String, CopyOnWriteArrayList<Evidence>> evidence = new ConcurrentHashMap<>();

    @Override
    public void save(Evidence item) {
        if (item == null || item.getTaskId() == null) {
            return;
        }
        evidence.computeIfAbsent(item.getTaskId(), key -> new CopyOnWriteArrayList<>()).add(item);
    }

    @Override
    public List<Evidence> listByTask(String taskId) {
        return List.copyOf(evidence.getOrDefault(taskId, new CopyOnWriteArrayList<>()));
    }
}