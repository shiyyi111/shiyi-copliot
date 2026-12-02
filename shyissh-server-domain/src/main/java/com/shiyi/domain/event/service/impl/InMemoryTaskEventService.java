package com.shiyi.domain.event.service.impl;

import com.shiyi.domain.event.model.entity.TaskEvent;
import com.shiyi.domain.event.model.valobj.TaskEventType;
import com.shiyi.domain.event.service.TaskEventService;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * 内存实现：只追加，不修改。
 */
public class InMemoryTaskEventService implements TaskEventService {

    private final Map<String, List<TaskEvent>> store = new ConcurrentHashMap<>();
    private volatile Consumer<TaskEvent> listener;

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
        store.computeIfAbsent(taskId, key -> new CopyOnWriteArrayList<>()).add(event);
        Consumer<TaskEvent> current = listener;
        if (current != null) {
            current.accept(event);
        }
        return event;
    }

    @Override
    public List<TaskEvent> list(String taskId) {
        return new ArrayList<>(store.getOrDefault(taskId, List.of()));
    }
}