package com.shiyi.domain.knowledge.service;

import com.shiyi.domain.knowledge.model.entity.KnowledgeDraft;
import com.shiyi.domain.report.model.entity.TaskReport;

import java.util.List;

public interface KnowledgeService {

    KnowledgeDraft draftFromReport(TaskReport report);

    void promote(String draftId);

    List<KnowledgeDraft> search(String query, int limit);
}