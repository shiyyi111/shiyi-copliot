package com.shiyi.domain.event.service;

import com.shiyi.domain.event.model.entity.TaskEvent;
import com.shiyi.domain.event.model.valobj.TaskEventType;

import java.util.List;
import java.util.function.Consumer;

public interface TaskEventService {

    TaskEvent append(String taskId, TaskEventType type, String payloadJson);

    List<TaskEvent> list(String taskId);

    /** 可选：注册新事件监听器（SSE 实时推送用）。 */
    default void setListener(Consumer<TaskEvent> listener) {
    }
}