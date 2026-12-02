package com.shiyi.test.observability;

import com.shiyi.domain.observability.service.TaskMetrics;
import org.junit.Test;

import java.util.Map;

import static org.junit.Assert.assertEquals;

/**
 * T-OBS-001 / 002。
 */
public class TaskMetricsTest {

    @Test
    public void should_count_events() {
        TaskMetrics metrics = new TaskMetrics();
        metrics.taskCreated();
        metrics.taskCompleted();
        metrics.approvalDecided();
        metrics.redisFallback();
        Map<String, Long> snapshot = metrics.snapshot();
        assertEquals(1L, snapshot.get("tasks").longValue());
        assertEquals(1L, snapshot.get("completed").longValue());
        assertEquals(1L, snapshot.get("approvals").longValue());
        assertEquals(1L, snapshot.get("redisFallbacks").longValue());
    }
}