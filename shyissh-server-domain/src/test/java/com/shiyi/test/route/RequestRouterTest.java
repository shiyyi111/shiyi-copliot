package com.shiyi.test.route;

import com.shiyi.domain.agent.model.valobj.intent.IntentResultVO;
import com.shiyi.domain.agent.model.valobj.intent.IntentTypeEnumVO;
import com.shiyi.domain.agent.service.IIntentService;
import com.shiyi.domain.agent.service.route.AgentRoute;
import com.shiyi.domain.agent.service.route.RequestRouter;
import com.shiyi.domain.agent.service.route.RouteDecision;
import com.shiyi.domain.task.model.entity.Task;
import com.shiyi.domain.task.model.valobj.TaskStatus;
import com.shiyi.domain.task.service.TaskService;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 服务端路由：只读走对话，写操作和活动任务走任务。
 */
public class RequestRouterTest {

    private final IIntentService intentService = mock(IIntentService.class);
    private final TaskService taskService = mock(TaskService.class);
    private final RequestRouter router = router();

    @Test
    public void writeIntentShouldRouteToTask() {
        when(intentService.classify(anyString(), anyString(), anyString()))
                .thenReturn(result(IntentTypeEnumVO.DIAGNOSE, 0.9d));

        RouteDecision decision = router.route("s1", "u1", "帮我重启 nginx", null);

        assertEquals(AgentRoute.TASK, decision.route());
    }

    @Test
    public void readOnlyIntentShouldRouteToChat() {
        when(intentService.classify(anyString(), anyString(), anyString()))
                .thenReturn(result(IntentTypeEnumVO.DIAGNOSE, 0.9d));

        RouteDecision decision = router.route("s1", "u1", "nginx 502 是怎么回事", null);

        assertEquals(AgentRoute.CHAT, decision.route());
    }

    @Test
    public void activeTaskShouldContinueTask() {
        when(taskService.get("t1")).thenReturn(Task.builder()
                .id("t1").sessionId("s1").userId("u1").status(TaskStatus.DIAGNOSIS_INCOMPLETE).build());

        RouteDecision decision = router.route("s1", "u1", "继续", "t1");

        assertEquals(AgentRoute.TASK, decision.route());
        assertEquals("t1", decision.taskId());
    }

    private IntentResultVO result(IntentTypeEnumVO intent, double confidence) {
        return IntentResultVO.builder().intent(intent).confidence(confidence).build();
    }

    private RequestRouter router() {
        RequestRouter target = new RequestRouter();
        inject(target, "intentService", intentService);
        inject(target, "taskService", taskService);
        return target;
    }

    private static void inject(Object target, String field, Object value) {
        try {
            java.lang.reflect.Field declared = target.getClass().getDeclaredField(field);
            declared.setAccessible(true);
            declared.set(target, value);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}