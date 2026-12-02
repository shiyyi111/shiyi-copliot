package com.shiyi.domain.workflow;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.shiyi.domain.change.model.entity.ChangeRequest;
import com.shiyi.domain.change.model.entity.ChangeStep;
import com.shiyi.domain.change.model.valobj.ChangeStatus;
import com.shiyi.domain.task.model.entity.Task;
import com.shiyi.domain.verify.model.entity.VerificationCheck;
import com.shiyi.domain.verify.model.entity.VerificationPlan;
import com.shiyi.domain.verify.model.valobj.CheckType;
import com.shiyi.domain.verify.model.valobj.OnFail;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * 把诊断结论转成结构化变更单。
 *
 * <p>为什么单独一个类、而不是让九节点图直接产出 ChangeRequest：
 * 九节点是 ReAct 诊断循环，模型在循环里输出的是自然语言；变更单需要稳定 JSON、
 * 可校验、可计算 planHash。把“生成计划”隔离成一次独立调用，失败时可以回退为
 * “只诊断、不变更”，不会把整轮对话拖垮。</p>
 *
 * <p>生成失败/模型不可用时返回 null，工作流据此走只读报告；不伪造变更计划。</p>
 */
@Service
public class ChangePlanner {

    private static final Logger log = LoggerFactory.getLogger(ChangePlanner.class);

    private static final int MAX_STEPS = 10;

    private final ObjectProvider<ChatModel> chatModelProvider;

    public ChangePlanner(ObjectProvider<ChatModel> chatModelProvider) {
        this.chatModelProvider = chatModelProvider;
    }

    /**
     * @return 变更单草案；不需要变更或无法生成时返回 null
     */
    public ChangeRequest plan(Task task) {
        ChatModel chatModel = chatModelProvider == null ? null : chatModelProvider.getIfAvailable();
        if (chatModel == null) {
            log.info("[change] 没有可用 ChatModel，跳过变更计划生成 task={}", task.getId());
            return null;
        }
        try {
            String text = chatModel.call(new Prompt(List.of(
                    new SystemMessage(systemPrompt()),
                    new UserMessage(userPrompt(task))
            ))).getResult().getOutput().getText();
            return parse(task, text);
        } catch (Exception e) {
            log.warn("[change] 变更计划生成失败 task={}: {}", task.getId(), e.getMessage());
            return null;
        }
    }

    private String systemPrompt() {
        return """
                你是 SSH 运维变更计划生成器。只输出一个 JSON 对象，不要 Markdown、不要解释。
                JSON 结构：
                {
                  "needChange": true,
                  "target": "目标主机或服务",
                  "action": "restart|cleanup|config|scale|other",
                  "steps": [{"seq":1,"command":"单条 shell 命令","description":"说明"}],
                  "impact": ["影响面"],
                  "rollbackSteps": [{"seq":1,"command":"回滚命令","description":"说明"}],
                  "verification": {"checks":[
                    {"id":"c1","type":"COMMAND","target":"验证命令","expected":"期望输出片段","timeoutMs":30000,"onFail":"ROLLBACK"}
                  ]}
                }
                硬性规则：
                1. 只有诊断结论明确、存在可执行修复动作时才 needChange=true；否则 false。
                2. steps 1-10 条，每条一个命令；rollbackSteps 必须与 steps 一一对应（同样的 seq、同样的数量），并给出 3-5 个 verification checks。
                3. 禁止 rm -rf /、mkfs、dd of=/dev/、shutdown、reboot、iptables、drop database 等破坏性命令。
                4. 不确定时宁可 needChange=false，不要编造命令。
                """;
    }

    private String userPrompt(Task task) {
        return "用户请求：\n" + nullSafe(task.getInput())
                + "\n\n诊断结论：\n" + nullSafe(task.getDiagnosis())
                + "\n\n目标主机/终端：" + nullSafe(task.getTerminalSessionId());
    }

    private ChangeRequest parse(Task task, String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        String json = stripCodeFence(text);
        JSONObject object = JSON.parseObject(json);
        if (object == null || !object.getBooleanValue("needChange")) {
            return null;
        }
        List<ChangeStep> steps = steps(object.getJSONArray("steps"));
        List<ChangeStep> rollback = steps(object.getJSONArray("rollbackSteps"));
        if (steps.isEmpty() || rollback.isEmpty()) {
            log.info("[change] 计划缺少步骤或回滚，放弃 task={}", task.getId());
            return null;
        }
        VerificationPlan verification = verification(object.getJSONObject("verification"));
        List<String> impact = strings(object.getJSONArray("impact"));
        return ChangeRequest.builder()
                .id(java.util.UUID.randomUUID().toString())
                .taskId(task.getId())
                .target(object.getString("target"))
                .action(object.getString("action"))
                .steps(steps)
                .rollbackSteps(rollback)
                .verification(verification)
                .impact(impact)
                .status(ChangeStatus.DRAFT)
                .createdAt(new java.util.Date())
                .updatedAt(new java.util.Date())
                .build();
    }

    private List<ChangeStep> steps(JSONArray array) {
        List<ChangeStep> result = new ArrayList<>();
        if (array == null) {
            return result;
        }
        for (int i = 0; i < array.size() && result.size() < MAX_STEPS; i++) {
            JSONObject item = array.getJSONObject(i);
            if (item == null) {
                continue;
            }
            String command = item.getString("command");
            if (command == null || command.isBlank()) {
                continue;
            }
            result.add(ChangeStep.builder()
                    .id(java.util.UUID.randomUUID().toString())
                    .seq(item.getIntValue("seq") <= 0 ? result.size() + 1 : item.getIntValue("seq"))
                    .command(command.strip())
                    .description(nullSafe(item.getString("description")))
                    .build());
        }
        return result;
    }

    private VerificationPlan verification(JSONObject object) {
        List<VerificationCheck> checks = new ArrayList<>();
        JSONArray array = object == null ? null : object.getJSONArray("checks");
        if (array != null) {
            for (int i = 0; i < array.size() && checks.size() < 5; i++) {
                JSONObject item = array.getJSONObject(i);
                if (item == null || item.getString("target") == null) {
                    continue;
                }
                checks.add(VerificationCheck.builder()
                        .id(item.getString("id") == null ? "c" + (i + 1) : item.getString("id"))
                        .type(checkType(item.getString("type")))
                        .target(item.getString("target"))
                        .expected(nullSafe(item.getString("expected")))
                        .timeoutMs(item.getIntValue("timeoutMs") <= 0 ? 30000 : item.getIntValue("timeoutMs"))
                        .onFail(onFail(item.getString("onFail")))
                        .build());
            }
        }
        return VerificationPlan.builder().checks(checks).build();
    }

    private CheckType checkType(String value) {
        try {
            return value == null ? CheckType.COMMAND : CheckType.valueOf(value.toUpperCase());
        } catch (Exception e) {
            return CheckType.COMMAND;
        }
    }

    private OnFail onFail(String value) {
        try {
            return value == null ? OnFail.ROLLBACK : OnFail.valueOf(value.toUpperCase());
        } catch (Exception e) {
            return OnFail.ROLLBACK;
        }
    }

    private List<String> strings(JSONArray array) {
        List<String> result = new ArrayList<>();
        if (array != null) {
            for (int i = 0; i < array.size(); i++) {
                String value = array.getString(i);
                if (value != null && !value.isBlank()) {
                    result.add(value);
                }
            }
        }
        return result;
    }

    private String stripCodeFence(String text) {
        String value = text.strip();
        if (value.startsWith("```")) {
            int firstNewline = value.indexOf('\n');
            int lastFence = value.lastIndexOf("```");
            if (firstNewline >= 0 && lastFence > firstNewline) {
                value = value.substring(firstNewline + 1, lastFence).strip();
            }
        }
        int start = value.indexOf('{');
        int end = value.lastIndexOf('}');
        return start >= 0 && end > start ? value.substring(start, end + 1) : value;
    }

    private String nullSafe(String value) {
        return value == null ? "" : value;
    }
}