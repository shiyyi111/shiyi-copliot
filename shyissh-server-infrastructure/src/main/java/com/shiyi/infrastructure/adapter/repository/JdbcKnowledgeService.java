package com.shiyi.infrastructure.adapter.repository;

import com.shiyi.domain.knowledge.model.entity.KnowledgeDraft;
import com.shiyi.domain.knowledge.model.valobj.KnowledgeTrust;
import com.shiyi.domain.knowledge.service.KnowledgeService;
import com.shiyi.domain.report.model.entity.TaskReport;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.Date;
import java.util.List;

/**
 * 知识飞轮复用旧表 agent_wiki：
 * trust = AUTHORITATIVE/REVIEWED/DRAFT，source_task_id 记录来源任务。
 */
public class JdbcKnowledgeService implements KnowledgeService {

    private final JdbcTemplate jdbc;

    public JdbcKnowledgeService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public KnowledgeDraft draftFromReport(TaskReport report) {
        String title = report.getSymptom() == null ? "未命名任务" : report.getSymptom();
        String body = report.getMarkdown();
        String sourceTaskId = report.getTaskId() == null ? "" : report.getTaskId();
        Date now = new Date();
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement("""
                    INSERT INTO agent_wiki
                      (user_id, host_key, title, content, tags, source, trust, source_task_id, created_at)
                    VALUES ('', '', ?, ?, '', 'agent', 'DRAFT', ?, ?)
                    """, Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, title);
            ps.setString(2, body);
            ps.setString(3, sourceTaskId);
            ps.setTimestamp(4, new Timestamp(now.getTime()));
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        String id = key == null ? "" : String.valueOf(key.longValue());
        return KnowledgeDraft.builder()
                .id(id)
                .title(title)
                .body(body)
                .trust(KnowledgeTrust.DRAFT)
                .sourceTaskId(sourceTaskId)
                .createdAt(now)
                .build();
    }

    @Override
    public void promote(String draftId) {
        int rows = jdbc.update("UPDATE agent_wiki SET trust='REVIEWED' WHERE id=?",
                Long.parseLong(draftId));
        if (rows == 0) {
            throw new IllegalArgumentException("KNOWLEDGE_NOT_FOUND: " + draftId);
        }
    }

    @Override
    public List<KnowledgeDraft> search(String query, int limit) {
        String q = query == null ? "" : query;
        return jdbc.query("""
                SELECT * FROM agent_wiki
                WHERE (? = '' OR title LIKE CONCAT('%', ?, '%') OR content LIKE CONCAT('%', ?, '%'))
                ORDER BY FIELD(trust, 'AUTHORITATIVE', 'REVIEWED', 'DRAFT'), created_at DESC
                LIMIT ?
                """, (rs, rowNum) -> KnowledgeDraft.builder()
                .id(String.valueOf(rs.getLong("id")))
                .title(rs.getString("title"))
                .body(rs.getString("content"))
                .trust(KnowledgeTrust.valueOf(rs.getString("trust")))
                .sourceTaskId(rs.getString("source_task_id"))
                .createdAt(new Date(rs.getTimestamp("created_at").getTime()))
                .build(), q, q, q, Math.max(0, limit));
    }
}