-- ============================================================
-- 修复 shiyissh 库中文备注乱码（copilot v1.2）
--
-- 现象：
--   agent_task / task_evidence / change_request / change_step /
--   verification_result / task_report / task_event /
--   approval_request / tool_audit 九张表的表备注、字段备注显示为
--   “浠诲姟鑱氬悎”这类乱码；agent_wiki.source_task_id 同样乱码。
--
-- 原因（已从 binlog 确认）：
--   建表时客户端连接字符集是 gbk：
--     /*!\C gbk */
--     SET @@session.character_set_client=28, ...
--   SQL 文件本身是 UTF-8，中文备注的 UTF-8 字节被服务器按 GBK 解释，
--   再以 utf8mb4 存入，形成“UTF-8 -> GBK -> UTF-8”的双重编码。
--
-- 修复方式：
--   用 utf8mb4 连接执行本脚本，只改 COMMENT，不改字段类型、默认值、
--   索引和数据。脚本可重复执行。
--
-- 备注文本来源：
--   建表时写入 binlog 的原始 CREATE TABLE 语句；与当前仓库脚本的个别
--   措辞可能略有差异（例如 task_event 表备注），语义一致。
--
-- 执行前建议备份：
--   mysqldump --default-character-set=utf8mb4 -uroot -p shiyissh > shiyissh_before_comment_fix.sql
--
-- 执行：
--   mysql --default-character-set=utf8mb4 -uroot -p < fix-comments-utf8mb4.sql
--   或在 DataGrip 里打开本文件，确认当前连接是 shiyissh 后整体执行。
-- ============================================================

SET NAMES utf8mb4;
USE `shiyissh`;

-- 1. agent_task
ALTER TABLE `agent_task` COMMENT = '任务聚合';
ALTER TABLE `agent_task`
    MODIFY COLUMN `id`            VARCHAR(36)  NOT NULL COMMENT '任务 ID',
    MODIFY COLUMN `session_id`    VARCHAR(64)  NOT NULL COMMENT '会话 ID',
    MODIFY COLUMN `user_id`       VARCHAR(64)  NOT NULL COMMENT '用户 ID',
    MODIFY COLUMN `input`         TEXT         NOT NULL COMMENT '用户原始输入',
    MODIFY COLUMN `contract_json` TEXT         NULL     COMMENT 'TaskContract JSON（action/target/risk/evidenceNeeded）',
    MODIFY COLUMN `target`        VARCHAR(255) NOT NULL DEFAULT '' COMMENT '目标主机/服务',
    MODIFY COLUMN `status`        VARCHAR(32)  NOT NULL COMMENT '任务状态',
    MODIFY COLUMN `diagnosis`     TEXT         NULL     COMMENT '诊断结论',
    MODIFY COLUMN `change_id`     VARCHAR(36)  NULL     COMMENT '关联变更单',
    MODIFY COLUMN `report_id`     VARCHAR(36)  NULL     COMMENT '关联报告';

-- 2. task_evidence
ALTER TABLE `task_evidence` COMMENT = '任务证据';
ALTER TABLE `task_evidence`
    MODIFY COLUMN `id`         VARCHAR(36)   NOT NULL COMMENT '证据 ID',
    MODIFY COLUMN `task_id`    VARCHAR(36)   NOT NULL COMMENT '任务 ID',
    MODIFY COLUMN `command`    TEXT          NULL     COMMENT '命令/查询',
    MODIFY COLUMN `exit_code`  INT           NULL     COMMENT '退出码，非命令来源可空',
    MODIFY COLUMN `summary`    TEXT          NULL     COMMENT '摘要',
    MODIFY COLUMN `key_lines`  TEXT          NULL     COMMENT '关键行，JSON 或换行分隔',
    MODIFY COLUMN `confidence` DECIMAL(3, 2) NULL     COMMENT '置信度';

-- 3. change_request
ALTER TABLE `change_request` COMMENT = '变更单';
ALTER TABLE `change_request`
    MODIFY COLUMN `id`                VARCHAR(36)  NOT NULL COMMENT '变更单 ID',
    MODIFY COLUMN `task_id`           VARCHAR(36)  NOT NULL COMMENT '任务 ID',
    MODIFY COLUMN `target`            VARCHAR(255) NOT NULL DEFAULT '' COMMENT '目标',
    MODIFY COLUMN `action`            VARCHAR(64)  NOT NULL DEFAULT '' COMMENT '动作',
    MODIFY COLUMN `status`            VARCHAR(32)  NOT NULL COMMENT '变更状态',
    MODIFY COLUMN `plan_json`         LONGTEXT     NULL     COMMENT '步骤/影响面计划',
    MODIFY COLUMN `rollback_json`     LONGTEXT     NULL     COMMENT '回滚步骤',
    MODIFY COLUMN `verification_json` LONGTEXT     NULL     COMMENT '验证计划',
    MODIFY COLUMN `plan_hash`         VARCHAR(64)  NOT NULL DEFAULT '' COMMENT '计划指纹',
    MODIFY COLUMN `approval_id`       VARCHAR(36)  NULL     COMMENT '审批单',
    MODIFY COLUMN `expires_at`        TIMESTAMP    NULL     COMMENT '审批过期时间';

-- 4. change_step
ALTER TABLE `change_step` COMMENT = '变更步骤执行记录';
ALTER TABLE `change_step`
    MODIFY COLUMN `id`            VARCHAR(36)  NOT NULL COMMENT '步骤 ID',
    MODIFY COLUMN `change_id`     VARCHAR(36)  NOT NULL COMMENT '变更单 ID',
    MODIFY COLUMN `seq`           INT          NOT NULL COMMENT '顺序',
    MODIFY COLUMN `command`       TEXT         NOT NULL COMMENT '命令',
    MODIFY COLUMN `description`   VARCHAR(512) NOT NULL DEFAULT '' COMMENT '说明',
    MODIFY COLUMN `exit_code`     INT          NULL     COMMENT '退出码',
    MODIFY COLUMN `output_digest` TEXT         NULL     COMMENT '输出摘要/引用';

-- 5. verification_result
ALTER TABLE `verification_result` COMMENT = '验证结果';
ALTER TABLE `verification_result`
    MODIFY COLUMN `id`         VARCHAR(36)  NOT NULL COMMENT '结果 ID',
    MODIFY COLUMN `change_id`  VARCHAR(36)  NOT NULL COMMENT '变更单 ID',
    MODIFY COLUMN `check_id`   VARCHAR(64)  NOT NULL DEFAULT '' COMMENT '检查项 ID',
    MODIFY COLUMN `target`     VARCHAR(512) NOT NULL DEFAULT '' COMMENT '检查目标',
    MODIFY COLUMN `expected`   TEXT         NULL     COMMENT '期望值',
    MODIFY COLUMN `actual`     TEXT         NULL     COMMENT '实际值';

-- 6. task_report
ALTER TABLE `task_report` COMMENT = '任务报告';
ALTER TABLE `task_report`
    MODIFY COLUMN `id`       VARCHAR(36) NOT NULL COMMENT '报告 ID',
    MODIFY COLUMN `task_id`  VARCHAR(36) NOT NULL COMMENT '任务 ID',
    MODIFY COLUMN `markdown` LONGTEXT    NOT NULL COMMENT 'Markdown 正文';

-- 7. task_event
ALTER TABLE `task_event` COMMENT = '任务事件（报告/审计/回放共用）';
ALTER TABLE `task_event`
    MODIFY COLUMN `id`           VARCHAR(36) NOT NULL COMMENT '事件 ID',
    MODIFY COLUMN `task_id`      VARCHAR(36) NOT NULL COMMENT '任务 ID',
    MODIFY COLUMN `type`         VARCHAR(32) NOT NULL COMMENT '事件类型',
    MODIFY COLUMN `payload_json` TEXT        NULL     COMMENT '事件载荷';

-- 8. approval_request
ALTER TABLE `approval_request` COMMENT = '整单审批（v1.2）';
ALTER TABLE `approval_request`
    MODIFY COLUMN `id`         VARCHAR(36) NOT NULL COMMENT '审批单 ID',
    MODIFY COLUMN `task_id`    VARCHAR(36) NOT NULL COMMENT '任务 ID',
    MODIFY COLUMN `change_id`  VARCHAR(36) NOT NULL COMMENT '变更单 ID',
    MODIFY COLUMN `user_id`    VARCHAR(64) NOT NULL COMMENT '发起用户',
    MODIFY COLUMN `plan_hash`  VARCHAR(64) NOT NULL DEFAULT '' COMMENT '审批时的计划指纹',
    MODIFY COLUMN `expires_at` TIMESTAMP   NULL     COMMENT '过期时间';

-- 9. tool_audit
ALTER TABLE `tool_audit` COMMENT = '工具执行审计';
ALTER TABLE `tool_audit`
    MODIFY COLUMN `id`        VARCHAR(36) NOT NULL COMMENT '审计 ID',
    MODIFY COLUMN `task_id`   VARCHAR(36) NOT NULL DEFAULT '' COMMENT '任务 ID',
    MODIFY COLUMN `change_id` VARCHAR(36) NOT NULL DEFAULT '' COMMENT '变更单 ID',
    MODIFY COLUMN `step_id`   VARCHAR(36) NOT NULL DEFAULT '' COMMENT '步骤 ID',
    MODIFY COLUMN `command`   TEXT        NULL     COMMENT '命令',
    MODIFY COLUMN `exit_code` INT         NULL     COMMENT '退出码',
    MODIFY COLUMN `executed`  TINYINT(1)  NOT NULL DEFAULT 0 COMMENT '是否执行';

-- 10. agent_wiki：只有 source_task_id 是乱码，其余备注正常
ALTER TABLE `agent_wiki`
    MODIFY COLUMN `source_task_id` VARCHAR(36) NOT NULL DEFAULT '' COMMENT '来源任务（Agent 草稿）';

-- 验证：表备注
SELECT TABLE_NAME, TABLE_COMMENT
FROM information_schema.TABLES
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME IN (
      'agent_task', 'task_evidence', 'change_request', 'change_step',
      'verification_result', 'task_report', 'task_event',
      'approval_request', 'tool_audit'
  )
ORDER BY TABLE_NAME;

-- 验证：字段备注
SELECT TABLE_NAME, COLUMN_NAME, COLUMN_COMMENT
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME IN (
      'agent_task', 'task_evidence', 'change_request', 'change_step',
      'verification_result', 'task_report', 'task_event',
      'approval_request', 'tool_audit', 'agent_wiki'
  )
  AND COLUMN_COMMENT <> ''
ORDER BY TABLE_NAME, ORDINAL_POSITION;