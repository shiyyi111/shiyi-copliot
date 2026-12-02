package com.shiyi.domain.change.adapter;

import com.shiyi.domain.change.model.entity.ChangeRequest;
import com.shiyi.domain.change.model.entity.ChangeStep;
import com.shiyi.domain.execute.model.entity.ExecResult;
import com.shiyi.domain.verify.model.entity.VerificationResult;

import java.util.Set;

public interface ChangeRepository {

    void save(ChangeRequest change);

    ChangeRequest findById(String id);

    /** 按任务查最新一张变更单；工作流恢复/审批回调时用。 */
    default ChangeRequest findByTask(String taskId) {
        return null;
    }

    /** 步骤执行台账：状态、exit code、输出摘要。 */
    default void updateStepResult(String changeId, ChangeStep step, ExecResult result) {
    }

    /** 验证结果落库；实现方可以选择不持久化。 */
    default void saveVerification(VerificationResult result) {
    }

    /** 已执行（含失败/超时）的步骤序号；回滚只回滚这些步骤。 */
    default Set<Integer> listExecutedSeqs(String changeId) {
        return Set.of();
    }
}