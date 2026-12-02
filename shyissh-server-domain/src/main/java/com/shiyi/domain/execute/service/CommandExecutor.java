package com.shiyi.domain.execute.service;

import com.shiyi.domain.execute.model.entity.ExecResult;
import com.shiyi.domain.execute.model.entity.ExecutionContext;

import java.time.Duration;

public interface CommandExecutor {

    ExecResult execute(String stepId, String command, Duration timeout);

    /**
     * 带执行上下文的执行入口。
     * <p>
     * 默认实现忽略上下文，保证内存执行器和旧调用方不用改；真实 SSH 执行器覆盖它，
     * 从上下文里取 terminalSessionId，避免把“在哪台机器执行”写进单例字段。
     */
    default ExecResult execute(String stepId, String command, Duration timeout, ExecutionContext context) {
        return execute(stepId, command, timeout);
    }
}