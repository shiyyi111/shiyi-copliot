package com.shiyi.trigger.http;

import com.shiyi.domain.observability.service.TaskMetrics;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 任务级指标：任务数/完成/失败/审批/回滚/Redis 降级。
 */
@RestController
@RequestMapping("/api/metrics")
public class MetricsController {

    private final TaskMetrics taskMetrics;

    public MetricsController(TaskMetrics taskMetrics) {
        this.taskMetrics = taskMetrics;
    }

    @GetMapping
    public Map<String, Long> snapshot() {
        return taskMetrics.snapshot();
    }
}