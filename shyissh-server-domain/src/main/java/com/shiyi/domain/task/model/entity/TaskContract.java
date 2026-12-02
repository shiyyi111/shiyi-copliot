package com.shiyi.domain.task.model.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 任务契约：自然语言输入的结构化结果。
 * <p>
 * 只影响工具白名单、风险等级、上下文模板，不做分支路由。
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class TaskContract {

    /** QUERY / DIAGNOSE / CHANGE / EXPLAIN / CHAT */
    private String action;

    private String target;

    /** READ_ONLY / CONFIRM / BLOCK */
    private String risk;

    private List<String> evidenceNeeded;

    /** 已经执行过几次诊断；0 = 初次，1 = 已续查一次，防止无限续查。 */
    @Builder.Default
    private int diagnosisAttempt = 0;
}