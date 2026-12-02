-- ============================================================
-- shyissh-copilot v1.2 接线迁移（在 copilot-v1.2.sql 之后执行）
--
-- 作用：
--   1. agent_task 增加 terminal_session_id / agent_name，工作流执行变更时
--      复用创建任务时的同一条 SSH 会话；
--   2. contract_json 兜底（新库 copilot-v1.2.sql 已包含，存量库可能没有）。
--
-- 特性：幂等。MySQL 8 不支持 ADD COLUMN IF NOT EXISTS，这里用存储过程查
-- information_schema 后再执行，重复跑不会报错。
-- ============================================================

-- 连接字符集必须是 utf8mb4，否则中文 COMMENT 会按 latin1/gbk 存入，显示为乱码。
SET NAMES utf8mb4;

DELIMITER //

DROP PROCEDURE IF EXISTS copilot_add_column //
CREATE PROCEDURE copilot_add_column(
    IN p_table VARCHAR(64),
    IN p_column VARCHAR(64),
    IN p_definition VARCHAR(512)
)
BEGIN
    IF NOT EXISTS(
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = DATABASE()
          AND table_name = p_table
          AND column_name = p_column
    ) THEN
        SET @ddl = CONCAT('ALTER TABLE `', p_table, '` ADD COLUMN ', p_definition);
        PREPARE stmt FROM @ddl;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END IF;
END //

DELIMITER ;

CALL copilot_add_column('agent_task', 'terminal_session_id',
    '`terminal_session_id` VARCHAR(64) NOT NULL DEFAULT '''' AFTER `input`');

CALL copilot_add_column('agent_task', 'agent_name',
    '`agent_name` VARCHAR(64) NOT NULL DEFAULT '''' AFTER `terminal_session_id`');

CALL copilot_add_column('agent_task', 'contract_json',
    '`contract_json` TEXT NULL AFTER `agent_name`');

DROP PROCEDURE IF EXISTS copilot_add_column;

-- 验证（执行后可手工跑）：
-- SHOW COLUMNS FROM agent_task LIKE 'terminal_session_id';
-- SHOW COLUMNS FROM agent_task LIKE 'agent_name';
-- SHOW COLUMNS FROM agent_task LIKE 'contract_json';