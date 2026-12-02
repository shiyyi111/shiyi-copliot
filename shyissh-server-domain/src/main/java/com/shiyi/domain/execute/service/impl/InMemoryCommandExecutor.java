package com.shiyi.domain.execute.service.impl;

import com.shiyi.domain.execute.model.entity.ExecResult;
import com.shiyi.domain.execute.service.CommandExecutor;

import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 内存实现：用于领域单测和演示；生产替换为 SSH 适配器。
 */
public class InMemoryCommandExecutor implements CommandExecutor {

    private final Map<String, ExecResult> results = new ConcurrentHashMap<>();
    private final Set<String> executed = ConcurrentHashMap.newKeySet();

    public void stub(String stepId, ExecResult result) {
        results.put(stepId, result);
    }

    @Override
    public ExecResult execute(String stepId, String command, Duration timeout) {
        if (!executed.add(stepId)) {
            return new ExecResult(stepId, 0, "", "", false, true);
        }
        ExecResult result = results.get(stepId);
        if (result != null) {
            return result;
        }
        return new ExecResult(stepId, 0, "ok", "", false, false);
    }

    public boolean wasExecuted(String stepId) {
        return executed.contains(stepId);
    }
}