package com.shiyi.domain.evidence.adapter;

import com.shiyi.domain.evidence.model.entity.Evidence;

import java.util.List;

public interface EvidenceRepository {

    void save(Evidence evidence);

    List<Evidence> listByTask(String taskId);
}