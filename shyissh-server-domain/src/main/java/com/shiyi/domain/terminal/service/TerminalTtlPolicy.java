package com.shiyi.domain.terminal.service;

import java.time.Duration;
import java.time.Instant;

public class TerminalTtlPolicy {

    private final Duration idleTtl;

    public TerminalTtlPolicy(Duration idleTtl) {
        this.idleTtl = idleTtl;
    }

    public boolean expired(Instant lastAccess, Instant now) {
        if (lastAccess == null) {
            return true;
        }
        return lastAccess.plus(idleTtl).isBefore(now);
    }
}