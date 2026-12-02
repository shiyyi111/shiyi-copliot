package com.shiyi.domain.agent.service.route;

/**
 * 路由结果：只记录“为什么走这条链路”，不携带业务状态。
 */
public record RouteDecision(AgentRoute route,
                            String intent,
                            double confidence,
                            boolean writeIntent,
                            String taskId,
                            String reason) {

    public static RouteDecision chat(String intent, double confidence, boolean writeIntent, String reason) {
        return new RouteDecision(AgentRoute.CHAT, intent, confidence, writeIntent, "", reason);
    }

    public static RouteDecision task(String intent, double confidence, boolean writeIntent,
                                     String taskId, String reason) {
        return new RouteDecision(AgentRoute.TASK, intent, confidence, writeIntent,
                taskId == null ? "" : taskId, reason);
    }
}