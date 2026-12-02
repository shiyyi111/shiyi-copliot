package com.shiyi.api.dto.approval;

import lombok.Data;

@Data
public class ApprovalDecisionRequest {

    private String userId;

    /** APPROVE / REJECT / ALLOW_SESSION / CANCEL / EDIT */
    private String decision;

    /** EDIT 时的新计划指纹 */
    private String newPlanHash;

    /** EDIT 时的新计划 JSON（ChangeRequest）；服务端会重新校验并计算 planHash。 */
    private String editedPlanJson;
}