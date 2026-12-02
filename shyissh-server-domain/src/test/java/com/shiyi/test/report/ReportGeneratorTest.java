package com.shiyi.test.report;

import com.shiyi.domain.evidence.model.entity.Evidence;
import com.shiyi.domain.evidence.model.valobj.EvidenceSource;
import com.shiyi.domain.report.model.entity.TaskReport;
import com.shiyi.domain.report.service.impl.MarkdownReportGenerator;
import com.shiyi.domain.task.model.entity.Task;
import com.shiyi.domain.task.model.valobj.TaskStatus;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertTrue;

/**
 * T-RPT-001 / 004 / 007。
 */
public class ReportGeneratorTest {

    private final MarkdownReportGenerator generator = new MarkdownReportGenerator();

    @Test
    public void should_include_symptom_and_evidence_id() {
        Task task = Task.builder()
                .id("t1")
                .input("磁盘满了")
                .diagnosis("日志未轮转")
                .status(TaskStatus.COMPLETED)
                .evidence(List.of(Evidence.builder()
                        .id("e1")
                        .source(EvidenceSource.SSH)
                        .command("df -h")
                        .exitCode(0)
                        .summary("/ 使用率 95%")
                        .build()))
                .build();
        TaskReport report = generator.generate(task);
        assertTrue(report.getMarkdown().contains("磁盘满了"));
        assertTrue(report.getMarkdown().contains("日志未轮转"));
        assertTrue(report.getMarkdown().contains("e1"));
    }
}