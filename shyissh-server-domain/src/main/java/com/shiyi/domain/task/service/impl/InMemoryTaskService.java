package com.shiyi.domain.task.service.impl;

import com.shiyi.domain.event.model.valobj.TaskEventType;
import com.shiyi.domain.event.service.TaskEventService;
import com.shiyi.domain.task.model.entity.Task;
import com.shiyi.domain.task.model.entity.TaskContract;
import com.shiyi.domain.task.model.valobj.TaskStatus;
import com.shiyi.domain.task.service.TaskService;

import java.util.Date;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 内存实现：用于领域单测和本地演示；生产替换为 MySQL 仓储。
 */
public class InMemoryTaskService implements TaskService {

    private final Map<String, Task> tasks = new ConcurrentHashMap<>();
    private final Set<String> activeSessions = ConcurrentHashMap.newKeySet();
    private final TaskEventService events;

    public InMemoryTaskService() {
        this(null);
    }

    public InMemoryTaskService(TaskEventService events) {
        this.events = events;
    }

    @Override
    public synchronized Task create(String userId, String sessionId, String input) {
        return create(userId, sessionId, input, "", "");
    }

    @Override
    public synchronized Task create(String userId, String sessionId, String input,
                                    String terminalSessionId, String agentName) {
        if (input == null || input.isBlank()) {
            throw new IllegalArgumentException("input is blank");
        }
        if (sessionId == null || sessionId.isBlank()) {
            throw new IllegalArgumentException("sessionId is blank");
        }
        if (!activeSessions.add(sessionId)) {
            throw new IllegalStateException("TASK_BUSY: session is running");
        }
        Date now = new Date();
        Task task = Task.builder()
                .id(UUID.randomUUID().toString())
                .sessionId(sessionId)
                .userId(userId)
                .input(input)
                .terminalSessionId(terminalSessionId == null ? "" : terminalSessionId)
                .agentName(agentName == null ? "" : agentName)
                .status(TaskStatus.CREATED)
                .createdAt(now)
                .updatedAt(now)
                .build();
        tasks.put(task.getId(), task);
        appendEvent(task.getId(), TaskEventType.CREATED);
        return task;
    }

    @Override
    public Task get(String taskId) {
        Task task = tasks.get(taskId);
        if (task == null) {
            throw new IllegalArgumentException("TASK_NOT_FOUND: " + taskId);
        }
        return task;
    }

    @Override
    public synchronized Task transition(String taskId, TaskStatus target) {
        Task task = get(taskId);
        task.transition(target);
        appendEvent(task.getId(), TaskEventType.MILESTONE);
        if (target.isTerminal()) {
            activeSessions.remove(task.getSessionId());
        }
        return task;
    }

    @Override
    public synchronized void cancel(String taskId, String userId) {
        Task task = get(taskId);
        if (task.getStatus() == TaskStatus.EXECUTING || task.getStatus() == TaskStatus.VERIFYING) {
            throw new IllegalStateException("cannot cancel after execution started");
        }
        if (task.getStatus().isTerminal()) {
            throw new IllegalStateException("task already terminal");
        }
        task.transition(TaskStatus.CANCELLED);
        appendEvent(task.getId(), TaskEventType.CANCELLED);
        activeSessions.remove(task.getSessionId());
    }

    @Override
    public synchronized Task updateContract(String taskId, TaskContract contract) {
        Task task = get(taskId);
        task.setContract(contract);
        task.setUpdatedAt(new Date());
        return task;
    }

    @Override
    public synchronized Task saveResult(String taskId, String diagnosis, String changeId, String reportId) {
        Task task = get(taskId);
        if (diagnosis != null) {
            task.setDiagnosis(diagnosis);
        }
        if (changeId != null && !changeId.isBlank()) {
            task.setChangeId(changeId);
        }
        if (reportId != null && !reportId.isBlank()) {
            task.setReportId(reportId);
        }
        task.setUpdatedAt(new Date());
        return task;
    }

    private void appendEvent(String taskId, TaskEventType type) {
        if (events != null) {
            events.append(taskId, type, "{}");
        }
    }
}