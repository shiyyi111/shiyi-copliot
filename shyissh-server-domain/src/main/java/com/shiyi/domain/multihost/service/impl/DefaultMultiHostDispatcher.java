package com.shiyi.domain.multihost.service.impl;

import com.shiyi.domain.multihost.model.entity.HostResult;
import com.shiyi.domain.multihost.model.entity.MultiHostResult;
import com.shiyi.domain.multihost.service.MultiHostDispatcher;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

/**
 * 多主机只读诊断：并行执行，单个失败不影响其他结果。
 */
public class DefaultMultiHostDispatcher implements MultiHostDispatcher {

    private static final long TIMEOUT_SECONDS = 30;

    private final Function<String, String> probe;

    public DefaultMultiHostDispatcher(Function<String, String> probe) {
        this.probe = probe;
    }

    @Override
    public MultiHostResult dispatch(List<String> hosts, String task, int maxConcurrency) {
        if (hosts == null || hosts.isEmpty()) {
            return new MultiHostResult(List.of());
        }
        int threads = Math.max(1, Math.min(maxConcurrency, hosts.size()));
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        List<Future<HostResult>> futures = new ArrayList<>();
        try {
            for (String host : hosts) {
                futures.add(pool.submit(() -> {
                    try {
                        return new HostResult(host, true, probe.apply(host));
                    } catch (Exception e) {
                        return new HostResult(host, false, e.getMessage());
                    }
                }));
            }
            List<HostResult> results = new ArrayList<>();
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(TIMEOUT_SECONDS);
            for (int i = 0; i < futures.size(); i++) {
                String host = hosts.get(i);
                try {
                    long remain = Math.max(0, deadline - System.nanoTime());
                    results.add(futures.get(i).get(remain, TimeUnit.NANOSECONDS));
                } catch (Exception e) {
                    results.add(new HostResult(host, false, "timeout or interrupted"));
                }
            }
            return new MultiHostResult(results);
        } finally {
            pool.shutdownNow();
        }
    }
}