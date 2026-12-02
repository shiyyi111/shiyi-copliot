package com.shiyi.infrastructure.adapter.repository;

import com.shiyi.domain.event.model.entity.TaskEvent;
import com.shiyi.domain.event.model.valobj.TaskEventType;
import com.shiyi.domain.event.service.TaskEventService;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.Timestamp;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

public class JdbcTaskEventService implements TaskEventService {

    private final JdbcTemplate jdbc;
    private volatile Consumer<TaskEvent> listener;

    public JdbcTaskEventService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void setListener(Consumer<TaskEvent> listener) {
        this.listener = listener;
    }

    @Override
    public TaskEvent append(String taskId, TaskEventType type, String payloadJson) {
        TaskEvent event = TaskEvent.builder()
                .id(UUID.randomUUID().toString())
                .taskId(taskId)
                .type(type)
                .payloadJson(payloadJson)
                .createdAt(new Date())
                .build();
        jdbc.update("INSERT INTO task_event (id, task_id, type, payload_json, created_at) VALUES (?, ?, ?, ?, ?)",
                event.getId(), taskId, type.name(), payloadJson, new Timestamp(event.getCreatedAt().getTime()));
        Consumer<TaskEvent> current = listener;
        if (current != null) {
            current.accept(event);
        }
        return event;
    }

    @Override
    public List<TaskEvent> list(String taskId) {
        return jdbc.query("SELECT * FROM task_event WHERE task_id=? ORDER BY created_at, id",
                (rs, rowNum) -> TaskEvent.builder()
                        .id(rs.getString("id"))
                        .taskId(rs.getString("task_id"))
                        .type(TaskEventType.valueOf(rs.getString("type")))
                        .payloadJson(rs.getString("payload_json"))
                        .createdAt(new Date(rs.getTimestamp("created_at").getTime()))
                        .build(),
                taskId);
    }
}