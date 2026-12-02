package com.shiyi.infrastructure.adapter.repository;

import com.alibaba.fastjson.JSON;
import com.shiyi.domain.event.model.valobj.TaskEventType;
import com.shiyi.domain.event.service.TaskEventService;
import com.shiyi.domain.task.model.entity.Task;
import com.shiyi.domain.task.model.entity.TaskContract;
import com.shiyi.domain.task.model.valobj.TaskStatus;
import com.shiyi.domain.task.service.TaskService;
import com.shiyi.infrastructure.dao.IAgentTaskDao;
import com.shiyi.infrastructure.dao.po.AgentTaskPO;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;
import java.util.UUID;

/**
 * MySQL 任务仓储实现。
 */
public class MybatisTaskService implements TaskService {

    private final IAgentTaskDao dao;
    private final TaskEventService events;

    public MybatisTaskService(IAgentTaskDao dao) {
        this(dao, null);
    }

    public MybatisTaskService(IAgentTaskDao dao, TaskEventService events) {
        this.dao = dao;
        this.events = events;
    }

    @Override
    public Task create(String userId, String sessionId, String input) {
        return create(userId, sessionId, input, "", "");
    }

    @Override
    public Task create(String userId, String sessionId, String input,
                       String terminalSessionId, String agentName) {
        if (input == null || input.isBlank()) {
            throw new IllegalArgumentException("input is blank");
        }
        if (sessionId == null || sessionId.isBlank()) {
            throw new IllegalArgumentException("sessionId is blank");
        }
        if (dao.countActiveBySession(sessionId) > 0) {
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
        dao.insert(toPO(task));
        appendEvent(task.getId(), TaskEventType.CREATED);
        return task;
    }

    @Override
    public Task get(String taskId) {
        AgentTaskPO po = dao.queryById(taskId);
        if (po == null) {
            throw new IllegalArgumentException("TASK_NOT_FOUND: " + taskId);
        }
        return toEntity(po);
    }

    @Override
    public Task transition(String taskId, TaskStatus target) {
        Task task = get(taskId);
        if (!task.getStatus().canTransitionTo(target)) {
            throw new IllegalStateException("illegal task transition: " + task.getStatus() + " -> " + target);
        }
        int rows = dao.updateStatus(taskId, task.getStatus().name(), target.name());
        if (rows == 0) {
            throw new IllegalStateException("TASK_CONFLICT: status changed");
        }
        task.setStatus(target);
        task.setUpdatedAt(new Date());
        appendEvent(task.getId(), TaskEventType.MILESTONE);
        return task;
    }

    @Override
    public void cancel(String taskId, String userId) {
        Task task = get(taskId);
        if (task.getStatus() == TaskStatus.EXECUTING || task.getStatus() == TaskStatus.VERIFYING) {
            throw new IllegalStateException("cannot cancel after execution started");
        }
        if (task.getStatus().isTerminal()) {
            throw new IllegalStateException("task already terminal");
        }
        transition(taskId, TaskStatus.CANCELLED);
        appendEvent(taskId, TaskEventType.CANCELLED);
    }

    @Override
    public Task updateContract(String taskId, TaskContract contract) {
        Task task = get(taskId);
        dao.updateContract(taskId, contract == null ? null : JSON.toJSONString(contract),
                contract == null ? "" : nullToEmpty(contract.getAction()),
                contract == null ? "" : nullToEmpty(contract.getTarget()),
                contract == null ? "" : nullToEmpty(contract.getRisk()));
        task.setContract(contract);
        return task;
    }

    @Override
    public Task saveResult(String taskId, String diagnosis, String changeId, String reportId) {
        Task task = get(taskId);
        dao.updateResult(taskId,
                diagnosis == null ? task.getDiagnosis() : diagnosis,
                changeId == null || changeId.isBlank() ? task.getChangeId() : changeId,
                reportId == null || reportId.isBlank() ? task.getReportId() : reportId);
        return get(taskId);
    }

    private void appendEvent(String taskId, TaskEventType type) {
        if (events != null) {
            events.append(taskId, type, "{}");
        }
    }

    private AgentTaskPO toPO(Task task) {
        return AgentTaskPO.builder()
                .id(task.getId())
                .sessionId(task.getSessionId())
                .userId(task.getUserId())
                .input(task.getInput())
                .terminalSessionId(nullToEmpty(task.getTerminalSessionId()))
                .agentName(nullToEmpty(task.getAgentName()))
                .contractJson(task.getContract() == null ? null : JSON.toJSONString(task.getContract()))
                .action(task.getContract() == null ? "" : nullToEmpty(task.getContract().getAction()))
                .target(task.getContract() == null ? "" : nullToEmpty(task.getContract().getTarget()))
                .risk(task.getContract() == null ? "" : nullToEmpty(task.getContract().getRisk()))
                .status(task.getStatus().name())
                .diagnosis(task.getDiagnosis())
                .changeId(task.getChangeId())
                .reportId(task.getReportId())
                .createdAt(toLocalDateTime(task.getCreatedAt()))
                .updatedAt(toLocalDateTime(task.getUpdatedAt()))
                .build();
    }

    private Task toEntity(AgentTaskPO po) {
        return Task.builder()
                .id(po.getId())
                .sessionId(po.getSessionId())
                .userId(po.getUserId())
                .input(po.getInput())
                .terminalSessionId(po.getTerminalSessionId())
                .agentName(po.getAgentName())
                .contract(po.getContractJson() == null || po.getContractJson().isBlank()
                        ? null : JSON.parseObject(po.getContractJson(), TaskContract.class))
                .status(TaskStatus.valueOf(po.getStatus()))
                .diagnosis(po.getDiagnosis())
                .changeId(po.getChangeId())
                .reportId(po.getReportId())
                .createdAt(toDate(po.getCreatedAt()))
                .updatedAt(toDate(po.getUpdatedAt()))
                .build();
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private LocalDateTime toLocalDateTime(Date date) {
        return date == null ? null : LocalDateTime.ofInstant(date.toInstant(), ZoneId.systemDefault());
    }

    private Date toDate(LocalDateTime time) {
        return time == null ? null : Date.from(time.atZone(ZoneId.systemDefault()).toInstant());
    }
}