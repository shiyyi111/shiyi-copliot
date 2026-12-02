package com.shiyi.test.multihost;

import com.shiyi.domain.multihost.model.entity.MultiHostResult;
import com.shiyi.domain.multihost.service.impl.DefaultMultiHostDispatcher;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;

/**
 * T-MH-001 / 005。
 */
public class MultiHostTest {

    @Test
    public void should_aggregate_partial_failure() {
        DefaultMultiHostDispatcher dispatcher = new DefaultMultiHostDispatcher(host -> {
            if (host.equals("h2")) {
                throw new IllegalStateException("ssh failed");
            }
            return "ok";
        });
        MultiHostResult result = dispatcher.dispatch(List.of("h1", "h2", "h3"), "check disk", 3);
        assertEquals(3, result.total());
        assertEquals(2, result.successCount());
        assertEquals(1, result.failureCount());
    }
}