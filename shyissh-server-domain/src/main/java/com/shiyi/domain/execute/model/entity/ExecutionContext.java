package com.shiyi.domain.execute.model.entity;

/**
 * 执行上下文：变更执行时必须知道“在哪台机器、哪个任务、哪张变更单上执行”。
 *
 * <p>为什么不把 terminalSessionId 放进 CommandExecutor 的构造器：
 * 执行器是单例，终端会话是每次任务各自的；放构造器会让一个任务串到另一个任务的机器上。
 * 这里显式随每次 execute 传入，执行器本身无状态。</p>
 */
public record ExecutionContext(
        String terminalSessionId,
        String taskId,
        String changeId,
        String userId
) {

    public static ExecutionContext empty() {
        return new ExecutionContext("", "", "", "");
    }

    public boolean hasTerminal() {
        return terminalSessionId != null && !terminalSessionId.isBlank();
    }
}