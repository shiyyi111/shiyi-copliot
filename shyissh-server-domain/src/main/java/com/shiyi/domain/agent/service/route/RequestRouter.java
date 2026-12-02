package com.shiyi.domain.agent.service.route;

import com.shiyi.domain.agent.model.valobj.intent.IntentResultVO;
import com.shiyi.domain.agent.model.valobj.intent.IntentTypeEnumVO;
import com.shiyi.domain.agent.service.IIntentService;
import com.shiyi.domain.task.model.entity.Task;
import com.shiyi.domain.task.service.TaskService;
import jakarta.annotation.Resource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * 服务端路由：用户只发一句话，不再由前端选择接口。
 *
 * <p>规则优先：活动任务 > 明确写操作 > 写类意图 > 只读意图 > 兜底只读。
 * 模型只提供意图标签，最终路由由这里决定；模型不能把自己“路由”到写链路。</p>
 */
@Service
public class RequestRouter {

    private static final Logger log = LoggerFactory.getLogger(RequestRouter.class);

    @Resource
    private IIntentService intentService;

    @Resource
    private TaskService taskService;

    public RouteDecision route(String sessionId, String userId, String message, String taskId) {
        Task active = findActiveTask(taskId);
        if (active != null) {
            return RouteDecision.task("CONTINUE", 1.0d, true, active.getId(),
                    "会话已有进行中的任务，直接续任务");
        }

        IntentResultVO intent = classify(sessionId, userId, message);
        IntentTypeEnumVO type = intent == null || intent.getIntent() == null
                ? IntentTypeEnumVO.UNKNOWN : intent.getIntent();
        double confidence = intent == null ? 0d : intent.getConfidence();
        boolean write = WriteIntentDetector.looksLikeWrite(message);

        if (write) {
            return RouteDecision.task(type.name(), confidence, true, "",
                    "输入包含写操作语义，进入任务链路");
        }
        if (type == IntentTypeEnumVO.CONFIGURE || type == IntentTypeEnumVO.DEPLOY
                || type == IntentTypeEnumVO.EXECUTE || type == IntentTypeEnumVO.BACKUP) {
            return RouteDecision.task(type.name(), confidence, true, "",
                    "意图属于写操作，进入任务链路");
        }
        if (type == IntentTypeEnumVO.COMPOUND && write) {
            return RouteDecision.task(type.name(), confidence, true, "",
                    "复合意图包含写操作");
        }
        if (type == IntentTypeEnumVO.CONTINUE) {
            return RouteDecision.chat(type.name(), confidence, false,
                    "没有可续的进行中任务，先按只读对话处理");
        }
        return RouteDecision.chat(type.name(), confidence, false,
                "只读问答/诊断，走对话链路");
    }

    private Task findActiveTask(String taskId) {
        if (taskId == null || taskId.isBlank()) {
            return null;
        }
        try {
            Task task = taskService.get(taskId);
            return task != null && task.getStatus() != null && !task.getStatus().isTerminal()
                    ? task : null;
        } catch (Exception e) {
            log.debug("[route] taskId 不存在或不可读: {}", taskId);
            return null;
        }
    }

    private IntentResultVO classify(String sessionId, String userId, String message) {
        try {
            return intentService.classify(sessionId, userId, message);
        } catch (Exception e) {
            log.warn("[route] 意图识别失败，按只读兜底: {}", e.getMessage());
            return null;
        }
    }
}