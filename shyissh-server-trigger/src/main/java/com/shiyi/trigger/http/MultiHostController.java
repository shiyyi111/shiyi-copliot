package com.shiyi.trigger.http;

import com.shiyi.domain.multihost.model.entity.MultiHostResult;
import com.shiyi.domain.multihost.service.MultiHostDispatcher;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 多主机只读诊断：hosts 传已打开的 terminalSessionId，单台失败不影响其他结果。
 */
@RestController
@RequestMapping("/api/multihost")
public class MultiHostController {

    private final MultiHostDispatcher dispatcher;

    public MultiHostController(MultiHostDispatcher dispatcher) {
        this.dispatcher = dispatcher;
    }

    @PostMapping("/diagnose")
    public MultiHostResult diagnose(@RequestBody DiagnoseRequest request) {
        int concurrency = request.maxConcurrency() == null || request.maxConcurrency() <= 0
                ? 4 : request.maxConcurrency();
        return dispatcher.dispatch(request.hosts(), request.task(), concurrency);
    }

    public record DiagnoseRequest(List<String> hosts, String task, Integer maxConcurrency) {
    }
}