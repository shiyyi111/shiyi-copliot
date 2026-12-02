package com.shiyi.config;

import com.alibaba.fastjson.JSON;
import com.shiyi.domain.event.model.entity.TaskEvent;
import com.shiyi.trigger.http.TaskEventHub;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;

import java.nio.charset.StandardCharsets;

/**
 * 多实例任务事件广播：Redis Pub/Sub 收到后只推本机 SSE，不再次转发。
 * <p>Redis 不可用时容器会报连接错误，但 task_event 仍在 MySQL，Last-Event-ID 回放不受影响。</p>
 */
@Configuration
@ConditionalOnProperty(name = "app.redis.enabled", havingValue = "true", matchIfMissing = true)
public class TaskEventRedisConfig {

    private static final Logger log = LoggerFactory.getLogger(TaskEventRedisConfig.class);

    @Bean
    public RedisMessageListenerContainer taskEventRedisListener(RedisConnectionFactory connectionFactory,
                                                               TaskEventHub hub) {
        RedisMessageListenerContainer container = new RedisMessageListenerContainer();
        container.setConnectionFactory(connectionFactory);
        container.addMessageListener((message, pattern) -> {
            try {
                TaskEvent event = JSON.parseObject(
                        new String(message.getBody(), StandardCharsets.UTF_8), TaskEvent.class);
                if (event != null) {
                    hub.publishLocal(event);
                }
            } catch (Exception e) {
                log.warn("[sse] Redis 任务事件解析失败: {}", e.getMessage());
            }
        }, new ChannelTopic(TaskEventHub.REDIS_CHANNEL));
        return container;
    }
}