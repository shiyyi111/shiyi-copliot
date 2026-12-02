package com.shiyi.domain.agent.service.route;

/**
 * 一次用户输入应该进入哪条执行链路。
 */
public enum AgentRoute {
    /** 只读问答/诊断：走九节点对话图，不允许改动机器。 */
    CHAT,
    /** 变更：创建任务，走诊断 → 变更计划 → 审批 → 执行 → 验证 → 回滚。 */
    TASK
}