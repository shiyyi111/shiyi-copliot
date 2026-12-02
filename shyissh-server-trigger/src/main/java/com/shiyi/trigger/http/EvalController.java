package com.shiyi.trigger.http;

import com.shiyi.domain.eval.service.AgentEvalService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 120 条 Agent 任务集评测入口。
 * <p>默认只跑 10 条，避免一次请求打满模型额度；limit=0 表示全量。</p>
 */
@RestController
@RequestMapping("/api/eval")
public class EvalController {

    private final AgentEvalService evalService;

    public EvalController(AgentEvalService evalService) {
        this.evalService = evalService;
    }

    @PostMapping("/run")
    public AgentEvalService.EvalReport run(@RequestParam(defaultValue = "10") int limit) {
        return evalService.run(limit);
    }
}