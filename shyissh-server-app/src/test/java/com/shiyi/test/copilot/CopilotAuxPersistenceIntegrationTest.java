package com.shiyi.test.copilot;

import com.shiyi.domain.knowledge.model.entity.KnowledgeDraft;
import com.shiyi.domain.knowledge.model.valobj.KnowledgeTrust;
import com.shiyi.domain.knowledge.service.KnowledgeService;
import com.shiyi.domain.report.model.entity.TaskReport;
import com.shiyi.domain.template.service.ChangeTemplateService;
import jakarta.annotation.Resource;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit4.SpringRunner;

import java.util.Date;
import java.util.List;
import java.util.UUID;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * Knowledge / Template / Eval 落 MySQL 集成测试。
 */
@RunWith(SpringRunner.class)
@SpringBootTest(properties = {
        "app.copilot.store=mysql",
        "app.redis.enabled=false"
})
public class CopilotAuxPersistenceIntegrationTest {

    @Resource
    private KnowledgeService knowledgeService;

    @Resource
    private ChangeTemplateService changeTemplateService;

    @Test
    public void should_persist_knowledge_template_and_eval() {
        String tag = UUID.randomUUID().toString();
        KnowledgeDraft draft = knowledgeService.draftFromReport(TaskReport.builder()
                .taskId(UUID.randomUUID().toString())
                .symptom("nginx 502 " + tag)
                .markdown("# 502\n检查 php-fpm")
                .build());
        assertEquals(KnowledgeTrust.DRAFT, draft.getTrust());
        knowledgeService.promote(draft.getId());
        assertTrue(knowledgeService.search(tag, 10).stream()
                .anyMatch(d -> d.getId().equals(draft.getId())));

        assertTrue(changeTemplateService.list().stream()
                .anyMatch(t -> "restart-nginx".equals(t.getId())));
    }
}