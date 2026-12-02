package com.shiyi.domain.knowledge.service.impl;

import com.shiyi.domain.knowledge.model.entity.KnowledgeDraft;
import com.shiyi.domain.knowledge.model.valobj.KnowledgeTrust;
import com.shiyi.domain.knowledge.service.KnowledgeService;
import com.shiyi.domain.report.model.entity.TaskReport;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 知识飞轮最小实现：报告生成草稿，人工晋升；Agent 不能直接写权威知识。
 */
public class InMemoryKnowledgeService implements KnowledgeService {

    private final Map<String, KnowledgeDraft> store = new ConcurrentHashMap<>();

    @Override
    public KnowledgeDraft draftFromReport(TaskReport report) {
        KnowledgeDraft draft = KnowledgeDraft.builder()
                .id(UUID.randomUUID().toString())
                .title(report.getSymptom() == null ? "未命名任务" : report.getSymptom())
                .body(report.getMarkdown())
                .trust(KnowledgeTrust.DRAFT)
                .sourceTaskId(report.getTaskId())
                .createdAt(new Date())
                .build();
        store.put(draft.getId(), draft);
        return draft;
    }

    @Override
    public void promote(String draftId) {
        KnowledgeDraft draft = store.get(draftId);
        if (draft == null) {
            throw new IllegalArgumentException("KNOWLEDGE_NOT_FOUND: " + draftId);
        }
        draft.setTrust(KnowledgeTrust.REVIEWED);
    }

    @Override
    public List<KnowledgeDraft> search(String query, int limit) {
        String q = query == null ? "" : query.toLowerCase(Locale.ROOT);
        List<KnowledgeDraft> matched = new ArrayList<>();
        for (KnowledgeDraft draft : store.values()) {
            String text = (draft.getTitle() + " " + draft.getBody()).toLowerCase(Locale.ROOT);
            if (q.isBlank() || text.contains(q)) {
                matched.add(draft);
            }
        }
        matched.sort(Comparator.comparing((KnowledgeDraft d) -> d.getTrust().ordinal())
                .thenComparing(KnowledgeDraft::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())));
        return matched.stream().limit(Math.max(0, limit)).toList();
    }
}