package com.shiyi.domain.report.adapter;

import com.shiyi.domain.report.model.entity.TaskReport;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 内存报告仓储：单测/本地演示用。
 */
public class InMemoryTaskReportRepository implements TaskReportRepository {

    private final Map<String, TaskReport> reports = new ConcurrentHashMap<>();

    @Override
    public void save(TaskReport report) {
        if (report != null && report.getTaskId() != null) {
            reports.put(report.getTaskId(), report);
        }
    }

    @Override
    public TaskReport findReportByTask(String taskId) {
        return reports.get(taskId);
    }
}