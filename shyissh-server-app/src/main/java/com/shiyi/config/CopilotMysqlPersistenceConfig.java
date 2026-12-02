package com.shiyi.config;

import com.shiyi.domain.change.adapter.ChangeRepository;
import com.shiyi.domain.evidence.adapter.EvidenceRepository;
import com.shiyi.domain.event.service.TaskEventService;
import com.shiyi.domain.knowledge.service.KnowledgeService;
import com.shiyi.domain.report.adapter.TaskReportRepository;
import com.shiyi.domain.template.service.ChangeTemplateService;
import com.shiyi.infrastructure.adapter.repository.CopilotJdbcRepository;
import com.shiyi.infrastructure.adapter.repository.FileChangeTemplateService;
import com.shiyi.infrastructure.adapter.repository.JdbcKnowledgeService;
import com.shiyi.infrastructure.adapter.repository.JdbcTaskEventService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * MySQL 模式下的 v1.2 持久化 Bean。
 */
@Configuration
@ConditionalOnProperty(name = "app.copilot.store", havingValue = "mysql", matchIfMissing = true)
public class CopilotMysqlPersistenceConfig {

    @Bean
    public CopilotJdbcRepository copilotJdbcRepository(JdbcTemplate jdbcTemplate) {
        return new CopilotJdbcRepository(jdbcTemplate);
    }

    @Bean
    public ChangeRepository changeRepository(CopilotJdbcRepository repository) {
        return repository;
    }

    @Bean
    public EvidenceRepository evidenceRepository(CopilotJdbcRepository repository) {
        return repository;
    }

    @Bean
    @Primary
    public TaskReportRepository taskReportRepository(CopilotJdbcRepository repository) {
        return repository;
    }

    @Bean
    public TaskEventService jdbcTaskEventService(JdbcTemplate jdbcTemplate) {
        return new JdbcTaskEventService(jdbcTemplate);
    }

    @Bean
    public KnowledgeService jdbcKnowledgeService(JdbcTemplate jdbcTemplate) {
        return new JdbcKnowledgeService(jdbcTemplate);
    }

    @Bean
    public ChangeTemplateService changeTemplateService() {
        return new FileChangeTemplateService();
    }
}