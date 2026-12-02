package com.shiyi.domain.evidence.service;

import com.shiyi.domain.evidence.adapter.EvidenceRepository;
import com.shiyi.domain.evidence.model.entity.Evidence;
import com.shiyi.domain.evidence.model.valobj.EvidenceSource;
import com.shiyi.domain.event.model.valobj.TaskEventType;
import com.shiyi.domain.event.service.TaskEventService;
import com.shiyi.domain.security.service.Redactor;
import com.alibaba.fastjson.JSON;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 证据采集：诊断阶段每执行一条 SSH 命令，就把“命令 + 输出摘要 + exit code”落一条 Evidence。
 *
 * <p>为什么放在工具执行之后而不是报告生成时：报告只能看到最终结论，
 * 看不到“当时执行了什么、输出了什么”；证据必须是执行时的事实，不能事后补。</p>
 */
@Service
public class EvidenceRecorder {

    private static final Logger log = LoggerFactory.getLogger(EvidenceRecorder.class);

    private static final int SUMMARY_CHARS = 600;

    private static final int KEY_LINES = 12;

    private final ObjectProvider<EvidenceRepository> repositoryProvider;

    private final ObjectProvider<TaskEventService> eventServiceProvider;

    public EvidenceRecorder(ObjectProvider<EvidenceRepository> repositoryProvider,
                            ObjectProvider<TaskEventService> eventServiceProvider) {
        this.repositoryProvider = repositoryProvider;
        this.eventServiceProvider = eventServiceProvider;
    }

    /**
     * 记录一条命令证据；失败只记日志，绝不影响诊断主流程。
     */
    public void record(String taskId, String command, String output, Integer exitCode) {
        if (taskId == null || taskId.isBlank() || command == null || command.isBlank()) {
            return;
        }
        EvidenceRepository repository = repositoryProvider == null ? null : repositoryProvider.getIfAvailable();
        if (repository == null) {
            return;
        }
        try {
            Evidence evidence = Evidence.builder()
                    .id(UUID.randomUUID().toString())
                    .taskId(taskId)
                    .source(EvidenceSource.SSH)
                    .command(Redactor.redact(command))
                    .exitCode(exitCode)
                    .summary(Redactor.redact(summary(output)))
                    .keyLines(keyLines(output))
                    .createdAt(new Date())
                    .build();
            repository.save(evidence);
            TaskEventService events = eventServiceProvider == null
                    ? null : eventServiceProvider.getIfAvailable();
            if (events != null) {
                Map<String, Object> payload = new LinkedHashMap<>();
                payload.put("evidenceId", evidence.getId());
                payload.put("command", evidence.getCommand());
                payload.put("exitCode", evidence.getExitCode());
                events.append(taskId, TaskEventType.EVIDENCE, JSON.toJSONString(payload));
            }
        } catch (Exception e) {
            log.warn("[evidence] 证据落库失败 task={} command={}: {}", taskId, command, e.getMessage());
        }
    }

    private String summary(String output) {
        if (output == null) {
            return "";
        }
        String text = Redactor.redact(output.strip());
        return text.length() <= SUMMARY_CHARS ? text : text.substring(0, SUMMARY_CHARS) + "…";
    }

    private List<String> keyLines(String output) {
        if (output == null || output.isBlank()) {
            return List.of();
        }
        String[] lines = output.split("\\R");
        List<String> result = new ArrayList<>(KEY_LINES);
        for (String line : lines) {
            if (result.size() >= KEY_LINES) {
                break;
            }
            String text = Redactor.redact(line.strip());
            if (!text.isEmpty()) {
                result.add(text.length() <= 300 ? text : text.substring(0, 300));
            }
        }
        return result;
    }
}