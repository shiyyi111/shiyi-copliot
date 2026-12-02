package com.shiyi.trigger.http;

import com.alibaba.fastjson.JSON;
import com.shiyi.domain.event.model.entity.TaskEvent;
import com.shiyi.domain.event.service.TaskEventService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * 任务事件实时广播：先回放历史，再订阅新事件。
 */
@Component
public class TaskEventHub {

    private static final long TIMEOUT_MS = 10 * 60 * 1000L;

    /** 多实例广播频道；本机订阅后只做本地推送，避免回环。 */
    public static final String REDIS_CHANNEL = "copilot:task-events";

    private final TaskEventService eventService;

    private final Map<String, CopyOnWriteArrayList<SseEmitter>> subscribers = new ConcurrentHashMap<>();

    /** Redis 可选：不可用/未配置时只做本机广播。 */
    @Autowired(required = false)
    private StringRedisTemplate redisTemplate;

    @Value("${app.redis.enabled:true}")
    private boolean redisEnabled = true;

    public TaskEventHub(TaskEventService eventService) {
        this.eventService = eventService;
        eventService.setListener(this::publish);
    }

    public SseEmitter subscribe(String taskId, String lastEventId) {
        SseEmitter emitter = new SseEmitter(TIMEOUT_MS);
        List<TaskEvent> events = eventService.list(taskId);
        boolean after = lastEventId == null || lastEventId.isBlank();
        try {
            for (TaskEvent event : events) {
                if (!after) {
                    if (event.getId().equals(lastEventId)) {
                        after = true;
                    }
                    continue;
                }
                send(emitter, event);
            }
        } catch (IOException e) {
            emitter.completeWithError(e);
            return emitter;
        }
        subscribers.computeIfAbsent(taskId, key -> new CopyOnWriteArrayList<>()).add(emitter);
        Runnable remove = () -> remove(taskId, emitter);
        emitter.onCompletion(remove);
        emitter.onTimeout(remove);
        emitter.onError(error -> remove.run());
        return emitter;
    }

    public void publish(TaskEvent event) {
        publishLocal(event);
        if (!redisEnabled || redisTemplate == null) {
            return;
        }
        try {
            // 多实例：本机已推过一次，其他实例通过 Pub/Sub 收到后只做本地推送
            redisTemplate.convertAndSend(REDIS_CHANNEL, JSON.toJSONString(event));
        } catch (Exception e) {
            // Redis 是协调层不是事实源：广播失败不影响本机 SSE，事件仍可从 task_event 回放
        }
    }

    /** 只广播到本机订阅者；Redis 订阅回调走这里，避免再次转发形成回环。 */
    public void publishLocal(TaskEvent event) {
        List<SseEmitter> list = subscribers.get(event.getTaskId());
        if (list == null) {
            return;
        }
        for (SseEmitter emitter : list) {
            try {
                send(emitter, event);
            } catch (IOException e) {
                remove(event.getTaskId(), emitter);
                emitter.completeWithError(e);
            }
        }
    }

    private void send(SseEmitter emitter, TaskEvent event) throws IOException {
        emitter.send(SseEmitter.event()
                .id(event.getId())
                .name(event.getType().name())
                .data(event.getPayloadJson() == null ? "{}" : event.getPayloadJson()));
    }

    private void remove(String taskId, SseEmitter emitter) {
        CopyOnWriteArrayList<SseEmitter> list = subscribers.get(taskId);
        if (list != null) {
            list.remove(emitter);
        }
    }
}