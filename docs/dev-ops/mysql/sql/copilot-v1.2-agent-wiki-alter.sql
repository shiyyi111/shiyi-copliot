-- 存量库：给 agent_wiki 增加知识飞轮字段（只执行一次）
SET NAMES utf8mb4;

ALTER TABLE `agent_wiki`
    ADD COLUMN `trust` VARCHAR(16) NOT NULL DEFAULT 'REVIEWED'
        COMMENT 'AUTHORITATIVE/REVIEWED/DRAFT' AFTER `source`,
    ADD COLUMN `source_task_id` VARCHAR(36) NOT NULL DEFAULT ''
        COMMENT '来源任务（Agent 草稿）' AFTER `trust`;