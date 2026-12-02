package com.shiyi.api.dto.agent;

import lombok.Builder;
import lombok.Data;

/**
 * 统一入口的路由结果。前端只按 streamUrl 订阅，不再自己判断接口。
 */
@Data
@Builder
public class AgentRouteResponse {

    private String route;

    private String taskId;

    private String streamUrl;

    private String sessionId;

    private String intent;

    private double confidence;

    private String reason;
}