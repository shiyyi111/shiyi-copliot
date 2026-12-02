package com.shiyi.domain.report.adapter;

import com.shiyi.domain.report.model.entity.TaskReport;

public interface TaskReportRepository {

    void save(TaskReport report);

    TaskReport findReportByTask(String taskId);
}