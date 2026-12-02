package com.shiyi.domain.report.service;

import com.shiyi.domain.approval.model.entity.ApprovalRequest;
import com.shiyi.domain.change.model.entity.ChangeRequest;
import com.shiyi.domain.report.model.entity.TaskReport;
import com.shiyi.domain.rollback.model.entity.RollbackResult;
import com.shiyi.domain.task.model.entity.Task;
import com.shiyi.domain.verify.model.entity.VerificationResult;

public interface ReportGenerator {

    TaskReport generate(Task task);

    /**
     * 变更闭环报告：诊断 + 变更单 + 审批 + 验证 + 回滚。
     * <p>默认退回只读报告，保证旧实现不用改；模板实现会补齐所有段落。</p>
     */
    default TaskReport generate(Task task, ChangeRequest change, ApprovalRequest approval,
                                VerificationResult verification, RollbackResult rollback) {
        return generate(task);
    }
}