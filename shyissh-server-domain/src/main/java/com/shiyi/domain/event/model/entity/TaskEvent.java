package com.shiyi.domain.event.model.entity;

import com.shiyi.domain.event.model.valobj.TaskEventType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Date;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class TaskEvent {

    private String id;

    private String taskId;

    private TaskEventType type;

    private String payloadJson;

    private Date createdAt;
}