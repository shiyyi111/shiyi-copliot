package com.shiyi.domain.multihost.model.entity;

import java.util.List;

public record MultiHostResult(List<HostResult> results) {

    public int total() {
        return results.size();
    }

    public int successCount() {
        return (int) results.stream().filter(HostResult::success).count();
    }

    public int failureCount() {
        return total() - successCount();
    }
}