package com.shiyi.config;

import com.shiyi.domain.eval.service.EvalRunner;
import com.shiyi.domain.event.service.TaskEventService;
import com.shiyi.domain.event.service.impl.InMemoryTaskEventService;
import com.shiyi.domain.execute.service.CommandExecutor;
import com.shiyi.domain.execute.service.impl.InMemoryCommandExecutor;
import com.shiyi.domain.execute.service.impl.SshCommandExecutor;
import com.shiyi.domain.ssh.adapter.port.ITerminalSessionPort;
import com.shiyi.domain.ssh.service.ISshTerminalService;
import com.shiyi.domain.knowledge.service.KnowledgeService;
import com.shiyi.domain.knowledge.service.impl.InMemoryKnowledgeService;
import com.shiyi.domain.multihost.service.MultiHostDispatcher;
import com.shiyi.domain.multihost.service.impl.DefaultMultiHostDispatcher;
import com.shiyi.domain.observability.service.TaskMetrics;
import com.shiyi.domain.report.service.ReportGenerator;
import com.shiyi.domain.report.service.impl.MarkdownReportGenerator;
import com.shiyi.domain.rollback.service.RollbackExecutor;
import com.shiyi.domain.rollback.service.impl.DefaultRollbackExecutor;
import com.shiyi.domain.template.service.ChangeTemplateService;
import com.shiyi.domain.template.service.impl.InMemoryChangeTemplateService;
import com.shiyi.domain.terminal.service.TerminalTtlPolicy;
import com.shiyi.domain.agent.graph.support.GraphSshToolService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/**
 * v1.2 与存储无关的领域 Bean。
 */
@Configuration
public class CopilotDomainConfig {

    @Bean
    @org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(
            name = "app.copilot.store", havingValue = "memory")
    public TaskEventService taskEventService() {
        return new InMemoryTaskEventService();
    }

    @Bean
    public ReportGenerator reportGenerator() {
        return new MarkdownReportGenerator();
    }

    @Bean
    @org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(
            name = "app.execute.mode", havingValue = "ssh", matchIfMissing = true)
    public CommandExecutor sshCommandExecutor(ITerminalSessionPort terminalPort,
                                              ISshTerminalService terminalService) {
        return new SshCommandExecutor(terminalPort, terminalService);
    }

    @Bean
    @org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(
            name = "app.execute.mode", havingValue = "memory")
    public CommandExecutor inMemoryCommandExecutor() {
        return new InMemoryCommandExecutor();
    }

    @Bean
    public RollbackExecutor rollbackExecutor(CommandExecutor commandExecutor) {
        return new DefaultRollbackExecutor(commandExecutor);
    }

    @Bean
    @org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(
            name = "app.copilot.store", havingValue = "memory")
    public KnowledgeService knowledgeService() {
        return new InMemoryKnowledgeService();
    }

    @Bean
    @org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(
            name = "app.copilot.store", havingValue = "memory")
    public ChangeTemplateService changeTemplateService() {
        return new InMemoryChangeTemplateService();
    }

    @Bean
    public EvalRunner evalRunner() {
        return new EvalRunner();
    }

    @Bean
    public TaskMetrics taskMetrics() {
        return new TaskMetrics();
    }

    @Bean
    public TerminalTtlPolicy terminalTtlPolicy(
            @Value("${app.terminal.idle-ttl-ms:1800000}") long idleTtlMs) {
        return new TerminalTtlPolicy(Duration.ofMillis(idleTtlMs));
    }

    /**
     * 多主机只读诊断：hosts 是已打开的 terminalSessionId，probe 复用同一条 SSH 执行链路。
     * 单台失败由 DefaultMultiHostDispatcher 隔离，不影响其他主机结果。
     */
    @Bean
    public MultiHostDispatcher multiHostDispatcher(GraphSshToolService sshToolService) {
        return new DefaultMultiHostDispatcher(host ->
                sshToolService.execute("uptime; df -h; free -m", host));
    }
}