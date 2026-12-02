package com.shiyi.domain.knowledge.model.entity;

import com.shiyi.domain.knowledge.model.valobj.KnowledgeTrust;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Date;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class KnowledgeDraft {

    private String id;

    private String title;

    private String body;

    private KnowledgeTrust trust;

    private String sourceTaskId;

    private Date createdAt;
}