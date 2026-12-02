package com.shiyi.trigger.http;

import com.shiyi.domain.report.adapter.TaskReportRepository;
import com.shiyi.domain.report.model.entity.TaskReport;
import com.shiyi.domain.report.service.ReportGenerator;
import com.shiyi.domain.task.model.entity.Task;
import com.shiyi.domain.task.service.TaskService;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/tasks")
public class TaskReportController {

    private final TaskService taskService;
    private final ReportGenerator reportGenerator;
    private final ObjectProvider<TaskReportRepository> repositoryProvider;

    public TaskReportController(TaskService taskService,
                                ReportGenerator reportGenerator,
                                ObjectProvider<TaskReportRepository> repositoryProvider) {
        this.taskService = taskService;
        this.reportGenerator = reportGenerator;
        this.repositoryProvider = repositoryProvider;
    }

    @GetMapping("/{taskId}/report")
    public TaskReport report(@PathVariable String taskId) {
        Task task = taskService.get(taskId);
        TaskReportRepository repository = repositoryProvider.getIfAvailable();
        if (repository != null) {
            TaskReport existing = repository.findReportByTask(taskId);
            if (existing != null) {
                return existing;
            }
        }
        TaskReport report = reportGenerator.generate(task);
        if (repository != null) {
            repository.save(report);
        }
        return report;
    }
}