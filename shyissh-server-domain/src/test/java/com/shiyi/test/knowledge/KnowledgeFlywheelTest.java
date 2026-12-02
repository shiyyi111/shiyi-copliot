package com.shiyi.test.knowledge;

import com.shiyi.domain.knowledge.model.entity.KnowledgeDraft;
import com.shiyi.domain.knowledge.model.valobj.KnowledgeTrust;
import com.shiyi.domain.knowledge.service.impl.InMemoryKnowledgeService;
import com.shiyi.domain.report.model.entity.TaskReport;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;

/**
 * T-KF-001 / 002 / 005。
 */
public class KnowledgeFlywheelTest {

    private final InMemoryKnowledgeService service = new InMemoryKnowledgeService();

    @Test
    public void should_create_draft_and_promote() {
        KnowledgeDraft draft = service.draftFromReport(TaskReport.builder()
                .taskId("t1")
                .symptom("磁盘满了")
                .markdown("# 磁盘满\n清理日志")
                .build());
        assertEquals(KnowledgeTrust.DRAFT, draft.getTrust());
        service.promote(draft.getId());
        assertEquals(KnowledgeTrust.REVIEWED, draft.getTrust());
    }

    @Test
    public void should_search_by_text() {
        service.draftFromReport(TaskReport.builder()
                .taskId("t1").symptom("nginx 502").markdown("upstream timeout").build());
        List<KnowledgeDraft> hits = service.search("nginx", 10);
        assertEquals(1, hits.size());
    }
}