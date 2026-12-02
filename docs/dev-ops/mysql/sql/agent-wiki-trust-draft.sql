-- 存量库：Agent 直接写入的 wiki 先降为草稿，避免未经审核就进入 RAG。
-- 已通过知识飞轮晋升、带 source_task_id 的条目保持原信任级别。
SET NAMES utf8mb4;
USE `shiyissh`;

UPDATE `agent_wiki`
SET `trust` = 'DRAFT'
WHERE `source` = 'agent'
  AND `trust` = 'REVIEWED'
  AND `source_task_id` = '';