package com.shiyi.test.event;

import com.shiyi.domain.event.model.entity.TaskEvent;
import com.shiyi.domain.event.model.valobj.TaskEventType;
import com.shiyi.domain.event.service.impl.InMemoryTaskEventService;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;

/**
 * T-EVT-001 / 002 / 005。
 */
public class TaskEventTest {

    private final InMemoryTaskEventService service = new InMemoryTaskEventService();

    @Test
    public void should_append_and_list_in_order() {
        service.append("t1", TaskEventType.CREATED, "{}");
        service.append("t1", TaskEventType.MILESTONE, "{\"name\":\"diagnosed\"}");
        List<TaskEvent> events = service.list("t1");
        assertEquals(2, events.size());
        assertEquals(TaskEventType.CREATED, events.get(0).getType());
        assertEquals(TaskEventType.MILESTONE, events.get(1).getType());
    }
}