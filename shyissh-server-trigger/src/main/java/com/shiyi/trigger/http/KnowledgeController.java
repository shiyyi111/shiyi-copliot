package com.shiyi.trigger.http;

import com.shiyi.domain.knowledge.model.entity.KnowledgeDraft;
import com.shiyi.domain.knowledge.service.KnowledgeService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 知识飞轮：报告生成的 DRAFT 只能人工晋升为 REVIEWED。
 */
@RestController
@RequestMapping("/api/knowledge")
public class KnowledgeController {

    private final KnowledgeService knowledgeService;

    public KnowledgeController(KnowledgeService knowledgeService) {
        this.knowledgeService = knowledgeService;
    }

    @GetMapping("/search")
    public List<KnowledgeDraft> search(@RequestParam String q,
                                       @RequestParam(defaultValue = "5") int limit) {
        return knowledgeService.search(q, limit);
    }

    @PostMapping("/{draftId}/promote")
    public Map<String, String> promote(@PathVariable String draftId) {
        knowledgeService.promote(draftId);
        return Map.of("id", draftId, "trust", "REVIEWED");
    }
}