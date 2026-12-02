package com.shiyi.domain.observability.service;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 任务级指标：内存计数，供指标 API 读取；生产可替换为 Micrometer。
 */
public class TaskMetrics {

    private final AtomicLong tasks = new AtomicLong();
    private final AtomicLong completed = new AtomicLong();
    private final AtomicLong failed = new AtomicLong();
    private final AtomicLong approvals = new AtomicLong();
    private final AtomicLong rollbacks = new AtomicLong();
    private final AtomicLong redisFallbacks = new AtomicLong();

    public void taskCreated() {
        tasks.incrementAndGet();
    }

    public void taskCompleted() {
        completed.incrementAndGet();
    }

    public void taskFailed() {
        failed.incrementAndGet();
    }

    public void approvalDecided() {
        approvals.incrementAndGet();
    }

    public void rollback() {
        rollbacks.incrementAndGet();
    }

    public void redisFallback() {
        redisFallbacks.incrementAndGet();
    }

    public Map<String, Long> snapshot() {
        Map<String, Long> map = new LinkedHashMap<>();
        map.put("tasks", tasks.get());
        map.put("completed", completed.get());
        map.put("failed", failed.get());
        map.put("approvals", approvals.get());
        map.put("rollbacks", rollbacks.get());
        map.put("redisFallbacks", redisFallbacks.get());
        return map;
    }
}