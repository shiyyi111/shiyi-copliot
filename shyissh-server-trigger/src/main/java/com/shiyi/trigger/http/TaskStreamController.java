package com.shiyi.trigger.http;

import com.shiyi.domain.task.service.TaskService;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * 任务事件流：先回放 TaskEvent，再实时订阅新事件。
 */
@RestController
@RequestMapping("/api/tasks")
public class TaskStreamController {

    private final TaskService taskService;
    private final TaskEventHub eventHub;

    public TaskStreamController(TaskService taskService, TaskEventHub eventHub) {
        this.taskService = taskService;
        this.eventHub = eventHub;
    }

    @GetMapping(value = "/{taskId}/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@PathVariable String taskId,
                             @RequestParam(required = false) String lastEventId) {
        taskService.get(taskId);
        return eventHub.subscribe(taskId, lastEventId);
    }
}