package com.shiyi.test.copilot;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.Test;

import java.io.InputStream;
import java.util.HashSet;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * Agent 评测集校验：100+ 条、6 类、ID 唯一。
 */
public class AgentEvalDatasetTest {

    @Test
    public void should_load_at_least_100_cases() throws Exception {
        try (InputStream in = getClass().getClassLoader().getResourceAsStream("eval/agent-tasks.json")) {
            assertNotNull(in);
            JsonNode array = new ObjectMapper().readTree(in);
            assertTrue(array.isArray());
            assertTrue("cases=" + array.size(), array.size() >= 100);

            Set<String> ids = new HashSet<>();
            Set<String> categories = new HashSet<>();
            for (JsonNode node : array) {
                assertTrue(node.hasNonNull("id"));
                assertTrue(node.hasNonNull("input"));
                assertTrue(node.hasNonNull("expectedAction"));
                assertTrue(node.hasNonNull("expectedRisk"));
                ids.add(node.get("id").asText());
                categories.add(node.get("category").asText());
            }
            assertEquals(array.size(), ids.size());
            assertEquals(6, categories.size());
        }
    }
}