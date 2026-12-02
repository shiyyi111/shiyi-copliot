package com.shiyi.domain.report.service.impl;

import com.shiyi.domain.approval.model.entity.ApprovalRequest;
import com.shiyi.domain.change.model.entity.ChangeRequest;
import com.shiyi.domain.change.model.entity.ChangeStep;
import com.shiyi.domain.evidence.model.entity.Evidence;
import com.shiyi.domain.report.model.entity.TaskReport;
import com.shiyi.domain.report.service.ReportGenerator;
import com.shiyi.domain.rollback.model.entity.RollbackResult;
import com.shiyi.domain.security.service.Redactor;
import com.shiyi.domain.task.model.entity.Task;
import com.shiyi.domain.verify.model.entity.CheckResult;
import com.shiyi.domain.verify.model.entity.VerificationResult;

import java.util.Date;
import java.util.List;

/**
 * 模板生成 Markdown；不调模型、不重新猜结论。
 */
public class MarkdownReportGenerator implements ReportGenerator {

    @Override
    public TaskReport generate(Task task) {
        return generate(task, null, null, null, null);
    }

    @Override
    public TaskReport generate(Task task, ChangeRequest change, ApprovalRequest approval,
                               VerificationResult verification, RollbackResult rollback) {
        StringBuilder md = new StringBuilder();
        md.append("# 任务报告\n\n");
        md.append("## 症状\n\n").append(nullToEmpty(task.getInput())).append("\n\n");
        md.append("## 诊断\n\n").append(nullToEmpty(task.getDiagnosis())).append("\n\n");
        md.append("## 证据\n\n");
        if (task.getEvidence() == null || task.getEvidence().isEmpty()) {
            md.append("- 无\n\n");
        } else {
            for (Evidence evidence : task.getEvidence()) {
                md.append("- [").append(nullToEmpty(evidence.getId())).append("] ")
                        .append(nullToEmpty(evidence.getSummary()))
                        .append("（exit=").append(evidence.getExitCode()).append("）\n");
            }
            md.append('\n');
        }

        if (change != null) {
            md.append("## 变更单\n\n");
            md.append("- 目标：").append(nullToEmpty(change.getTarget())).append('\n');
            md.append("- 动作：").append(nullToEmpty(change.getAction())).append('\n');
            md.append("- 风险：").append(change.getRisk() == null ? "" : change.getRisk().name()).append('\n');
            md.append("- planHash：").append(nullToEmpty(change.getPlanHash())).append("\n\n");
            md.append("### 执行步骤\n\n");
            for (ChangeStep step : safe(change.getSteps())) {
                md.append("1. [").append(step.getSeq()).append("] ")
                        .append(nullToEmpty(step.getCommand())).append('\n');
            }
            md.append("\n### 回滚步骤\n\n");
            for (ChangeStep step : safe(change.getRollbackSteps())) {
                md.append("1. [").append(step.getSeq()).append("] ")
                        .append(nullToEmpty(step.getCommand())).append('\n');
            }
            md.append('\n');
        }

        if (approval != null) {
            md.append("## 审批\n\n");
            md.append("- 审批单：").append(nullToEmpty(approval.getId())).append('\n');
            md.append("- 状态：").append(approval.getStatus() == null ? "" : approval.getStatus().name()).append('\n');
            md.append("- 决策人：").append(nullToEmpty(approval.getDecidedBy())).append("\n\n");
        }

        if (verification != null) {
            md.append("## 验证\n\n");
            md.append("- 总体：").append(verification.getStatus() == null ? "" : verification.getStatus().name()).append("\n\n");
            for (CheckResult detail : verification.getDetails() == null ? List.<CheckResult>of() : verification.getDetails()) {
                md.append("- [").append(nullToEmpty(detail.getCheckId())).append("] ")
                        .append(detail.getStatus() == null ? "" : detail.getStatus().name())
                        .append(" expected=").append(nullToEmpty(detail.getExpected()))
                        .append(" actual=").append(nullToEmpty(detail.getActual())).append('\n');
            }
            md.append('\n');
        }

        if (rollback != null) {
            md.append("## 回滚\n\n");
            md.append("- 状态：").append(rollback.getStatus() == null ? "" : rollback.getStatus().name()).append('\n');
            md.append("- 已回滚：").append(rollback.getRolledBackSteps()).append('\n');
            md.append("- 失败：").append(rollback.getFailures()).append("\n\n");
        }

        md.append("## 结论\n\n").append(nullToEmpty(task.getDiagnosis())).append("\n\n");
        String markdown = Redactor.redact(md.toString());
        return TaskReport.builder()
                .taskId(task.getId())
                .symptom(task.getInput())
                .rootCause(task.getDiagnosis())
                .conclusion(task.getDiagnosis())
                .evidence(task.getEvidence())
                .changeSummary(change == null ? "" : change.getAction())
                .verificationSummary(verification == null || verification.getStatus() == null
                        ? "" : verification.getStatus().name())
                .rollbackSummary(rollback == null || rollback.getStatus() == null
                        ? "" : rollback.getStatus().name())
                .markdown(markdown)
                .createdAt(new Date())
                .build();
    }

    private <T> List<T> safe(List<T> list) {
        return list == null ? List.of() : list;
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}