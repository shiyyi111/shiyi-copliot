package com.shiyi.config;

import com.shiyi.domain.approval.service.ApprovalService;
import com.shiyi.domain.approval.service.impl.InMemoryApprovalService;
import com.shiyi.domain.change.adapter.ChangeRepository;
import com.shiyi.domain.change.adapter.InMemoryChangeRepository;
import com.shiyi.domain.event.service.TaskEventService;
import com.shiyi.domain.evidence.adapter.EvidenceRepository;
import com.shiyi.domain.evidence.adapter.InMemoryEvidenceRepository;
import com.shiyi.domain.report.adapter.InMemoryTaskReportRepository;
import com.shiyi.domain.report.adapter.TaskReportRepository;
import com.shiyi.domain.task.service.TaskService;
import com.shiyi.domain.task.service.impl.InMemoryTaskService;
import com.shiyi.infrastructure.adapter.repository.MybatisApprovalService;
import com.shiyi.infrastructure.adapter.repository.MybatisTaskService;
import com.shiyi.infrastructure.dao.IAgentTaskDao;
import com.shiyi.infrastructure.dao.IApprovalRequestDao;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 存储开关：默认 MySQL；单测/演示可设 app.copilot.store=memory。
 */
@Configuration
public class CopilotStoreConfig {

    @Bean
    @ConditionalOnProperty(name = "app.copilot.store", havingValue = "mysql", matchIfMissing = true)
    public TaskService mybatisTaskService(IAgentTaskDao dao, TaskEventService events) {
        return new MybatisTaskService(dao, events);
    }

    @Bean
    @ConditionalOnProperty(name = "app.copilot.store", havingValue = "mysql", matchIfMissing = true)
    public ApprovalService mybatisApprovalService(IApprovalRequestDao dao) {
        return new MybatisApprovalService(dao);
    }

    @Bean
    @ConditionalOnProperty(name = "app.copilot.store", havingValue = "memory")
    public TaskService inMemoryTaskService(TaskEventService events) {
        return new InMemoryTaskService(events);
    }

    @Bean
    @ConditionalOnProperty(name = "app.copilot.store", havingValue = "memory")
    public ApprovalService inMemoryApprovalService() {
        return new InMemoryApprovalService();
    }

    @Bean
    @ConditionalOnProperty(name = "app.copilot.store", havingValue = "memory")
    public ChangeRepository inMemoryChangeRepository() {
        return new InMemoryChangeRepository();
    }

    @Bean
    @ConditionalOnProperty(name = "app.copilot.store", havingValue = "memory")
    public TaskReportRepository inMemoryTaskReportRepository() {
        return new InMemoryTaskReportRepository();
    }

    @Bean
    @ConditionalOnProperty(name = "app.copilot.store", havingValue = "memory")
    public EvidenceRepository inMemoryEvidenceRepository() {
        return new InMemoryEvidenceRepository();
    }
}