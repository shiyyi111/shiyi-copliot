-- ============================================================
-- shyissh-copilot v1.2 最小实现 DDL（收敛版）
-- 数据库：MySQL 8
--
-- 设计原则：
--   1. 只为“独立生命周期 / 独立查询 / 独立审计 / 数据库级幂等”建表；
--   2. 步骤/验证/证据保留独立执行台账，不用 JSON 反复覆盖；
--   3. 审批决策写 approval_request + task_event，不再单独建 approval_audit；
--   4. 知识草稿复用 agent_wiki（加 trust/source_task_id 两列）；
--   5. 变更模板放文件，评测集放 test resources，不进业务库；
--   6. 旧表不改语义；整单审批用 approval_request，旧 agent_approval 保留兼容。
-- ============================================================

-- 连接字符集必须是 utf8mb4，否则中文 COMMENT 会按 latin1/gbk 存入，显示为乱码。
SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS `agent_task`
(
    `id`            VARCHAR(36)  NOT NULL COMMENT '任务 ID',
    `session_id`    VARCHAR(64)  NOT NULL COMMENT '会话 ID',
    `user_id`       VARCHAR(64)  NOT NULL COMMENT '用户 ID',
    `input`         TEXT         NOT NULL COMMENT '用户原始输入',
    `contract_json` TEXT         NULL COMMENT 'TaskContract JSON',
    `action`        VARCHAR(32)  NOT NULL DEFAULT '' COMMENT 'QUERY/DIAGNOSE/CHANGE/EXPLAIN/CHAT',
    `target`        VARCHAR(255) NOT NULL DEFAULT '' COMMENT '目标主机/服务',
    `risk`          VARCHAR(16)  NOT NULL DEFAULT '' COMMENT 'READ_ONLY/CONFIRM/BLOCK',
    `status`        VARCHAR(32)  NOT NULL COMMENT '任务状态',
    `diagnosis`     TEXT         NULL COMMENT '诊断结论',
    `change_id`     VARCHAR(36)  NULL COMMENT '关联变更单',
    `report_id`     VARCHAR(36)  NULL COMMENT '关联报告',
    `created_at`    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at`    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_task_session` (`session_id`, `created_at`),
    KEY `idx_task_status` (`status`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_general_ci COMMENT ='任务聚合';

CREATE TABLE IF NOT EXISTS `task_evidence`
(
    `id`          VARCHAR(36)   NOT NULL COMMENT '证据 ID',
    `task_id`     VARCHAR(36)   NOT NULL COMMENT '任务 ID',
    `source`      VARCHAR(16)   NOT NULL COMMENT 'SSH/METRIC/LOG/KNOWLEDGE/USER',
    `command`     TEXT          NULL COMMENT '命令/查询',
    `exit_code`   INT           NULL COMMENT '退出码',
    `summary`     TEXT          NULL COMMENT '摘要',
    `key_lines`   TEXT          NULL COMMENT '关键行（JSON）',
    `confidence`  DECIMAL(3, 2) NULL COMMENT '置信度',
    `created_at`  TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_evidence_task` (`task_id`, `created_at`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_general_ci COMMENT ='任务证据';

CREATE TABLE IF NOT EXISTS `change_request`
(
    `id`                VARCHAR(36)  NOT NULL COMMENT '变更单 ID',
    `task_id`           VARCHAR(36)  NOT NULL COMMENT '任务 ID',
    `target`            VARCHAR(255) NOT NULL DEFAULT '' COMMENT '目标',
    `action`            VARCHAR(64)  NOT NULL DEFAULT '' COMMENT '动作',
    `risk`              VARCHAR(16)  NOT NULL DEFAULT '' COMMENT 'LOW/MEDIUM/HIGH',
    `status`            VARCHAR(32)  NOT NULL COMMENT '变更状态',
    `plan_json`         LONGTEXT     NULL COMMENT '步骤 + 影响面',
    `rollback_json`     LONGTEXT     NULL COMMENT '回滚步骤',
    `verification_json` LONGTEXT     NULL COMMENT '验证计划 + 结果',
    `plan_hash`         VARCHAR(64)  NOT NULL DEFAULT '' COMMENT '计划指纹',
    `approval_id`       VARCHAR(36)  NULL COMMENT '审批单',
    `expires_at`        TIMESTAMP    NULL COMMENT '审批过期时间',
    `created_at`        TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at`        TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_change_task` (`task_id`),
    KEY `idx_change_status` (`status`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_general_ci COMMENT ='变更单';

CREATE TABLE IF NOT EXISTS `change_step`
(
    `id`            VARCHAR(36)  NOT NULL COMMENT '步骤 ID',
    `change_id`     VARCHAR(36)  NOT NULL COMMENT '变更单 ID',
    `seq`           INT          NOT NULL COMMENT '顺序',
    `command`       TEXT         NOT NULL COMMENT '命令',
    `description`   VARCHAR(512) NOT NULL DEFAULT '' COMMENT '说明',
    `status`        VARCHAR(16)  NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/SUCCESS/FAILED/SKIPPED',
    `exit_code`     INT          NULL COMMENT '退出码',
    `output_digest` TEXT         NULL COMMENT '输出摘要/引用',
    `started_at`    TIMESTAMP    NULL,
    `finished_at`   TIMESTAMP    NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_change_seq` (`change_id`, `seq`),
    KEY `idx_step_change` (`change_id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_general_ci COMMENT ='变更步骤执行台账';

CREATE TABLE IF NOT EXISTS `verification_result`
(
    `id`          VARCHAR(36)  NOT NULL COMMENT '结果 ID',
    `change_id`   VARCHAR(36)  NOT NULL COMMENT '变更单 ID',
    `check_id`    VARCHAR(64)  NOT NULL DEFAULT '' COMMENT '检查项 ID',
    `check_type`  VARCHAR(16)  NOT NULL DEFAULT '' COMMENT 'COMMAND/HTTP/METRIC/LOG',
    `target`      VARCHAR(512) NOT NULL DEFAULT '' COMMENT '检查目标',
    `expected`    TEXT         NULL COMMENT '期望值',
    `actual`      TEXT         NULL COMMENT '实际值',
    `status`      VARCHAR(16)  NOT NULL COMMENT 'PASS/FAIL/UNKNOWN',
    `created_at`  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_verify_change` (`change_id`),
    KEY `idx_verify_status` (`status`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_general_ci COMMENT ='验证结果';

CREATE TABLE IF NOT EXISTS `task_report`
(
    `id`          VARCHAR(36) NOT NULL COMMENT '报告 ID',
    `task_id`     VARCHAR(36) NOT NULL COMMENT '任务 ID',
    `markdown`    LONGTEXT    NOT NULL COMMENT 'Markdown 正文',
    `created_at`  TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_report_task` (`task_id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_general_ci COMMENT ='任务报告';

CREATE TABLE IF NOT EXISTS `task_event`
(
    `id`            VARCHAR(36) NOT NULL COMMENT '事件 ID',
    `task_id`       VARCHAR(36) NOT NULL COMMENT '任务 ID',
    `type`          VARCHAR(32) NOT NULL COMMENT '事件类型',
    `payload_json`  TEXT        NULL COMMENT '事件载荷',
    `created_at`    TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_event_task` (`task_id`, `created_at`),
    KEY `idx_event_type` (`type`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_general_ci COMMENT ='任务事件（回放/报告/审计共用）';

CREATE TABLE IF NOT EXISTS `approval_request`
(
    `id`            VARCHAR(36) NOT NULL COMMENT '审批单 ID',
    `task_id`       VARCHAR(36) NOT NULL COMMENT '任务 ID',
    `change_id`     VARCHAR(36) NOT NULL COMMENT '变更单 ID',
    `user_id`       VARCHAR(64) NOT NULL COMMENT '发起用户',
    `plan_hash`     VARCHAR(64) NOT NULL DEFAULT '' COMMENT '审批时的计划指纹',
    `status`        VARCHAR(16) NOT NULL COMMENT 'PENDING/APPROVED/REJECTED/EXPIRED/CANCELLED/EDITED',
    `decision`      VARCHAR(16) NOT NULL DEFAULT '' COMMENT 'APPROVE/REJECT/ALLOW_SESSION/CANCEL/EDIT',
    `expires_at`    TIMESTAMP   NULL COMMENT '过期时间',
    `decided_at`    TIMESTAMP   NULL,
    `decided_by`    VARCHAR(64) NOT NULL DEFAULT '',
    `created_at`    TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_approval_task` (`task_id`),
    KEY `idx_approval_change` (`change_id`),
    KEY `idx_approval_status` (`status`),
    KEY `idx_approval_expire` (`status`, `expires_at`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_general_ci COMMENT ='整单审批（v1.2）';

CREATE TABLE IF NOT EXISTS `tool_audit`
(
    `id`          VARCHAR(36) NOT NULL COMMENT '审计 ID',
    `task_id`     VARCHAR(36) NOT NULL DEFAULT '' COMMENT '任务 ID',
    `change_id`   VARCHAR(36) NOT NULL DEFAULT '' COMMENT '变更单 ID',
    `step_id`     VARCHAR(36) NOT NULL DEFAULT '' COMMENT '步骤 ID',
    `command`     TEXT        NULL COMMENT '命令',
    `exit_code`   INT         NULL COMMENT '退出码',
    `executed`    TINYINT(1)  NOT NULL DEFAULT 0 COMMENT '是否执行',
    `created_at`  TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_tool_task` (`task_id`),
    KEY `idx_tool_change` (`change_id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_general_ci COMMENT ='工具执行安全审计';

-- 知识草稿/审核：复用旧表 agent_wiki。
-- 需给 agent_wiki 增加：
--   trust VARCHAR(16) NOT NULL DEFAULT 'REVIEWED'
--   source_task_id VARCHAR(36) NOT NULL DEFAULT ''
-- 见 agent-wiki.sql（新库）与 copilot-v1.2-agent-wiki-alter.sql（存量库）。

-- 说明：
-- 1. 旧表 agent_approval 继续服务单命令审批；整单审批用 approval_request。
-- 2. graph_checkpoint 继续由 MysqlSaver 自动创建/维护。
-- 3. 变更模板放 templates/*.json；评测集放 src/test/resources/eval/*.json，不进业务库。
-- 4. 定时任务建议：
--    - approval_request 过期：status='PENDING' AND expires_at < now() → EXPIRED；
--    - task_event/tool_audit 按 created_at 归档。