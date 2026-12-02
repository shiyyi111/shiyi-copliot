package com.shiyi.domain.task.service;

import com.shiyi.domain.task.model.entity.Task;
import com.shiyi.domain.task.model.entity.TaskContract;
import com.shiyi.domain.task.model.valobj.TaskStatus;

/**
 * 任务服务。
 */
public interface TaskService {

    Task create(String userId, String sessionId, String input);

    /**
     * 创建任务时带上执行上下文。
     * <p>
     * 默认实现忽略新增字段，保证内存实现/旧调用方不用改；MySQL 实现会落库，
     * 变更执行阶段靠 {@code terminalSessionId} 找到同一条 SSH 会话。
     */
    default Task create(String userId, String sessionId, String input,
                        String terminalSessionId, String agentName) {
        return create(userId, sessionId, input);
    }

    Task get(String taskId);

    Task transition(String taskId, TaskStatus target);

    void cancel(String taskId, String userId);

    /** 保存自然语言结构化后的任务契约（动作/目标/风险）。 */
    default Task updateContract(String taskId, TaskContract contract) {
        return get(taskId);
    }

    /** 回写诊断结论、关联变更单/报告；任务创建后由工作流调用。 */
    default Task saveResult(String taskId, String diagnosis, String changeId, String reportId) {
        return get(taskId);
    }
}