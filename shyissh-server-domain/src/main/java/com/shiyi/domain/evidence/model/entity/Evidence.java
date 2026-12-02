package com.shiyi.domain.evidence.model.entity;

import com.shiyi.domain.evidence.model.valobj.EvidenceSource;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Date;
import java.util.List;

/**
 * 诊断/变更证据。
 * <p>
 * 只存摘要与引用，不存超大原文；原文由归档表或文件保存。
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class Evidence {

    private String id;

    private String taskId;

    private EvidenceSource source;

    private String command;

    private Integer exitCode;

    private String summary;

    private List<String> keyLines;

    private Double confidence;

    private Date createdAt;
}