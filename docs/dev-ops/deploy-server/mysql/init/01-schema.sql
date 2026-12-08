/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*!40111 SET @OLD_SQL_NOTES=@@SQL_NOTES, SQL_NOTES=0 */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `agent_approval` (
  `id` varchar(36) NOT NULL COMMENT '审批单号 UUID',
  `session_id` varchar(64) NOT NULL COMMENT '业务会话 ID',
  `user_id` varchar(64) NOT NULL DEFAULT '' COMMENT '发起用户',
  `thread_id` varchar(128) NOT NULL DEFAULT '' COMMENT '图运行 threadId',
  `terminal_session_id` varchar(64) NOT NULL DEFAULT '' COMMENT '本轮终端会话 ID（批准后复跑用）',
  `agent_name` varchar(64) NOT NULL DEFAULT '' COMMENT '入口 Agent（批准后复跑用）',
  `command` text NOT NULL COMMENT '待确认的原始命令',
  `reason` varchar(255) NOT NULL DEFAULT '' COMMENT '触发确认的规则原因',
  `status` varchar(16) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/APPROVED/REJECTED/EXPIRED',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `decided_at` datetime DEFAULT NULL,
  `decided_by` varchar(64) NOT NULL DEFAULT '',
  PRIMARY KEY (`id`),
  KEY `idx_session_status` (`session_id`,`status`),
  KEY `idx_user_status` (`user_id`,`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='危险命令人工审批单';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `agent_task` (
  `id` varchar(36) COLLATE utf8mb4_general_ci NOT NULL COMMENT '任务 ID',
  `session_id` varchar(64) COLLATE utf8mb4_general_ci NOT NULL COMMENT '会话 ID',
  `user_id` varchar(64) COLLATE utf8mb4_general_ci NOT NULL COMMENT '用户 ID',
  `input` text COLLATE utf8mb4_general_ci NOT NULL COMMENT '用户原始输入',
  `terminal_session_id` varchar(64) COLLATE utf8mb4_general_ci NOT NULL DEFAULT '',
  `agent_name` varchar(64) COLLATE utf8mb4_general_ci NOT NULL DEFAULT '',
  `contract_json` text COLLATE utf8mb4_general_ci COMMENT 'TaskContract JSON（action/target/risk/evidenceNeeded）',
  `action` varchar(32) COLLATE utf8mb4_general_ci NOT NULL DEFAULT '' COMMENT 'QUERY/DIAGNOSE/CHANGE/EXPLAIN/CHAT',
  `target` varchar(255) COLLATE utf8mb4_general_ci NOT NULL DEFAULT '' COMMENT '目标主机/服务',
  `risk` varchar(16) COLLATE utf8mb4_general_ci NOT NULL DEFAULT '' COMMENT 'READ_ONLY/CONFIRM/BLOCK',
  `status` varchar(32) COLLATE utf8mb4_general_ci NOT NULL COMMENT '任务状态',
  `diagnosis` text COLLATE utf8mb4_general_ci COMMENT '诊断结论',
  `change_id` varchar(36) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '关联变更单',
  `report_id` varchar(36) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '关联报告',
  `created_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_task_session` (`session_id`,`created_at`),
  KEY `idx_task_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='任务聚合';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `agent_wiki` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` varchar(64) COLLATE utf8mb4_general_ci NOT NULL DEFAULT '' COMMENT '归属用户，空串表示全局共享',
  `host_key` varchar(64) COLLATE utf8mb4_general_ci NOT NULL DEFAULT '' COMMENT '归属主机（connectionId），空串表示不限主机',
  `title` varchar(255) COLLATE utf8mb4_general_ci NOT NULL COMMENT '条目标题，检索结果直接展示',
  `content` text COLLATE utf8mb4_general_ci NOT NULL COMMENT '条目正文（Markdown 或纯文本）',
  `tags` varchar(255) COLLATE utf8mb4_general_ci NOT NULL DEFAULT '' COMMENT '逗号分隔标签，便于二次过滤',
  `source` varchar(32) COLLATE utf8mb4_general_ci NOT NULL DEFAULT 'manual' COMMENT '来源：manual/agent/conversation',
  `trust` varchar(16) COLLATE utf8mb4_general_ci NOT NULL DEFAULT 'REVIEWED' COMMENT 'AUTHORITATIVE/REVIEWED/DRAFT',
  `source_task_id` varchar(36) COLLATE utf8mb4_general_ci NOT NULL DEFAULT '' COMMENT '来源任务（Agent 草稿）',
  `hit_count` int NOT NULL DEFAULT '0' COMMENT '被检索命中次数，用于排序加权',
  `created_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `kind` varchar(16) COLLATE utf8mb4_general_ci NOT NULL DEFAULT 'wiki' COMMENT '类型：wiki / runbook / incident',
  `commands` text COLLATE utf8mb4_general_ci COMMENT '沉淀时附带的命令块',
  `content_hash` char(32) COLLATE utf8mb4_general_ci NOT NULL DEFAULT '' COMMENT 'sha256(正文) 前 16 位，判重与增量重建向量用',
  `embedding_status` tinyint NOT NULL DEFAULT '0' COMMENT '0=未向量化 1=已向量化 2=失败',
  `embedding_model` varchar(64) COLLATE utf8mb4_general_ci NOT NULL DEFAULT '' COMMENT '向量化所用模型',
  `version` int NOT NULL DEFAULT '1' COMMENT '版本；内容变更时 +1',
  `verified` tinyint NOT NULL DEFAULT '0' COMMENT '0=Agent 沉淀未复核 1=人工复核过',
  PRIMARY KEY (`id`),
  KEY `idx_user_host` (`user_id`,`host_key`),
  KEY `idx_emb_status` (`embedding_status`),
  FULLTEXT KEY `ft_wiki` (`title`,`content`) /*!50100 WITH PARSER `ngram` */ 
) ENGINE=InnoDB AUTO_INCREMENT=12 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='运维知识库（FULLTEXT ngram 检索）';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `approval_request` (
  `id` varchar(36) COLLATE utf8mb4_general_ci NOT NULL COMMENT '审批单 ID',
  `task_id` varchar(36) COLLATE utf8mb4_general_ci NOT NULL COMMENT '任务 ID',
  `change_id` varchar(36) COLLATE utf8mb4_general_ci NOT NULL COMMENT '变更单 ID',
  `user_id` varchar(64) COLLATE utf8mb4_general_ci NOT NULL COMMENT '发起用户',
  `plan_hash` varchar(64) COLLATE utf8mb4_general_ci NOT NULL DEFAULT '' COMMENT '审批时的计划指纹',
  `status` varchar(16) COLLATE utf8mb4_general_ci NOT NULL COMMENT 'PENDING/APPROVED/REJECTED/EXPIRED/CANCELLED/EDITED',
  `decision` varchar(16) COLLATE utf8mb4_general_ci NOT NULL DEFAULT '' COMMENT 'APPROVE/REJECT/ALLOW_SESSION/CANCEL/EDIT',
  `expires_at` timestamp NULL DEFAULT NULL COMMENT '过期时间',
  `decided_at` timestamp NULL DEFAULT NULL,
  `decided_by` varchar(64) COLLATE utf8mb4_general_ci NOT NULL DEFAULT '',
  `created_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_approval_task` (`task_id`),
  KEY `idx_approval_change` (`change_id`),
  KEY `idx_approval_status` (`status`),
  KEY `idx_approval_expire` (`status`,`expires_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='整单审批（v1.2）';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `change_request` (
  `id` varchar(36) COLLATE utf8mb4_general_ci NOT NULL COMMENT '变更单 ID',
  `task_id` varchar(36) COLLATE utf8mb4_general_ci NOT NULL COMMENT '任务 ID',
  `target` varchar(255) COLLATE utf8mb4_general_ci NOT NULL DEFAULT '' COMMENT '目标',
  `action` varchar(64) COLLATE utf8mb4_general_ci NOT NULL DEFAULT '' COMMENT '动作',
  `risk` varchar(16) COLLATE utf8mb4_general_ci NOT NULL DEFAULT '' COMMENT 'LOW/MEDIUM/HIGH',
  `status` varchar(32) COLLATE utf8mb4_general_ci NOT NULL COMMENT '变更状态',
  `plan_json` longtext COLLATE utf8mb4_general_ci COMMENT '步骤/影响面计划',
  `rollback_json` longtext COLLATE utf8mb4_general_ci COMMENT '回滚步骤',
  `verification_json` longtext COLLATE utf8mb4_general_ci COMMENT '验证计划',
  `plan_hash` varchar(64) COLLATE utf8mb4_general_ci NOT NULL DEFAULT '' COMMENT '计划指纹',
  `approval_id` varchar(36) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '审批单',
  `expires_at` timestamp NULL DEFAULT NULL COMMENT '审批过期时间',
  `created_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_change_task` (`task_id`),
  KEY `idx_change_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='变更单';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `change_step` (
  `id` varchar(36) COLLATE utf8mb4_general_ci NOT NULL COMMENT '步骤 ID',
  `change_id` varchar(36) COLLATE utf8mb4_general_ci NOT NULL COMMENT '变更单 ID',
  `seq` int NOT NULL COMMENT '顺序',
  `command` text COLLATE utf8mb4_general_ci NOT NULL COMMENT '命令',
  `description` varchar(512) COLLATE utf8mb4_general_ci NOT NULL DEFAULT '' COMMENT '说明',
  `status` varchar(16) COLLATE utf8mb4_general_ci NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/SUCCESS/FAILED/SKIPPED',
  `exit_code` int DEFAULT NULL COMMENT '退出码',
  `output_digest` text COLLATE utf8mb4_general_ci COMMENT '输出摘要/引用',
  `started_at` timestamp NULL DEFAULT NULL,
  `finished_at` timestamp NULL DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_change_seq` (`change_id`,`seq`),
  KEY `idx_step_change` (`change_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='变更步骤执行记录';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `chat_message` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `session_id` varchar(64) NOT NULL COMMENT '会话ID',
  `role` varchar(20) NOT NULL COMMENT '角色: user/assistant/tool/system',
  `content` text COMMENT '消息内容',
  `tool_name` varchar(100) DEFAULT NULL COMMENT '工具名称',
  `tool_call_id` varchar(100) DEFAULT NULL COMMENT '工具调用ID',
  `token_count` int DEFAULT '0' COMMENT '预估 token 数',
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_session_time` (`session_id`,`created_at`)
) ENGINE=InnoDB AUTO_INCREMENT=51 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='对话消息';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `chat_milestone` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `session_id` varchar(64) NOT NULL COMMENT '会话ID',
  `type` varchar(30) NOT NULL COMMENT '类型: TASK_CHANGE/ERROR/DECISION/...',
  `content` text COMMENT '内容摘要',
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_session_time` (`session_id`,`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='对话里程碑';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `chat_session` (
  `id` varchar(64) NOT NULL COMMENT '会话ID',
  `agent_id` varchar(64) NOT NULL COMMENT '智能体ID',
  `user_id` varchar(64) NOT NULL COMMENT '用户ID',
  `title` varchar(200) DEFAULT NULL COMMENT '会话标题',
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `message_count` int DEFAULT '0' COMMENT '消息数量',
  PRIMARY KEY (`id`),
  KEY `idx_user_agent` (`user_id`,`agent_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='对话会话';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `chat_session_summary` (
  `session_id` varchar(64) NOT NULL,
  `user_id` varchar(64) NOT NULL DEFAULT '',
  `summary` text NOT NULL,
  `covered_until_id` bigint NOT NULL DEFAULT '0',
  `increments` int NOT NULL DEFAULT '0',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`session_id`),
  KEY `idx_css_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `core_memory` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` varchar(64) NOT NULL DEFAULT 'default' COMMENT '用户ID',
  `scope` varchar(20) NOT NULL COMMENT '作用域: user/session',
  `category` varchar(30) NOT NULL COMMENT '分类: Rule/Preference/Decision/Correction/Fact',
  `title` varchar(200) NOT NULL COMMENT '记忆标题',
  `keywords` varchar(500) DEFAULT NULL COMMENT '关键词(逗号分隔)',
  `content` text COMMENT '记忆正文',
  `priority` int NOT NULL DEFAULT '3' COMMENT '优先级1-5(越高越重要)',
  `source_session_id` varchar(64) DEFAULT NULL COMMENT '来源会话ID',
  `use_count` int NOT NULL DEFAULT '1' COMMENT '使用次数',
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  `last_used_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_user_priority` (`user_id`,`priority`),
  KEY `idx_user_last_used` (`user_id`,`last_used_at`),
  KEY `idx_keywords` (`keywords`(191))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='核心记忆表(对话内学习+跨会话记忆)';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `graph_checkpoint` (
  `checkpoint_id` varchar(36) NOT NULL,
  `thread_id` varchar(36) NOT NULL,
  `node_id` varchar(255) DEFAULT NULL,
  `next_node_id` varchar(255) DEFAULT NULL,
  `state_data` json NOT NULL,
  `saved_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`checkpoint_id`),
  KEY `GRAPH_FK_THREAD` (`thread_id`),
  CONSTRAINT `GRAPH_FK_THREAD` FOREIGN KEY (`thread_id`) REFERENCES `graph_thread` (`thread_id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `graph_thread` (
  `thread_id` varchar(36) NOT NULL,
  `thread_name` varchar(255) DEFAULT NULL,
  `is_released` tinyint(1) NOT NULL DEFAULT '0',
  PRIMARY KEY (`thread_id`),
  UNIQUE KEY `IDX_GRAPH_THREAD_NAME_RELEASED` (`thread_name`,`is_released`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `long_term_memory` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` varchar(64) NOT NULL COMMENT '用户ID',
  `scope` varchar(16) NOT NULL DEFAULT 'USER' COMMENT '记忆作用域: USER/HOST/SESSION',
  `host_key` varchar(64) NOT NULL DEFAULT '' COMMENT '主机标识(scope=HOST 时有效, 其它为空串)',
  `session_id` varchar(64) DEFAULT NULL COMMENT '来源会话ID',
  `memory_type` varchar(50) NOT NULL COMMENT '记忆类型',
  `memory_key` varchar(128) NOT NULL COMMENT '记忆去重键',
  `content` text NOT NULL COMMENT '记忆内容',
  `keywords` varchar(512) DEFAULT NULL COMMENT '关键词集合',
  `source_role` varchar(20) DEFAULT NULL COMMENT '来源角色',
  `confidence` decimal(5,2) DEFAULT '0.50' COMMENT '置信度',
  `importance` decimal(3,2) NOT NULL DEFAULT '0.50' COMMENT '重要度 0~1',
  `hit_count` int DEFAULT '1' COMMENT '命中/更新次数',
  `last_used_at` timestamp NULL DEFAULT NULL COMMENT '最近一次被召回的时间',
  `expires_at` timestamp NULL DEFAULT NULL COMMENT '过期时间, NULL 表示不过期',
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `embedding_status` tinyint NOT NULL DEFAULT '0' COMMENT '0待索引 1已索引 2索引失败',
  `embedding_attempts` tinyint NOT NULL DEFAULT '0' COMMENT '索引尝试次数，达上限 3 后不再重试',
  `embedding_updated_at` datetime DEFAULT NULL COMMENT '最近一次索引成功时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_scope_key` (`user_id`,`scope`,`host_key`,`memory_type`,`memory_key`),
  KEY `idx_user_time` (`user_id`,`updated_at`),
  KEY `idx_scope_host` (`scope`,`host_key`),
  KEY `idx_user_used` (`user_id`,`last_used_at`),
  KEY `idx_lm_embedding` (`embedding_status`,`embedding_attempts`)
) ENGINE=InnoDB AUTO_INCREMENT=43 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='长期记忆';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `ops_synonym` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '自增主键',
  `alias` varchar(64) COLLATE utf8mb4_general_ci NOT NULL COMMENT '用户可能说的词',
  `canonical` varchar(128) COLLATE utf8mb4_general_ci NOT NULL COMMENT '归一化后的标准检索词',
  `lang` varchar(8) COLLATE utf8mb4_general_ci NOT NULL DEFAULT 'zh' COMMENT '语言：zh / en',
  `weight` decimal(3,2) NOT NULL DEFAULT '1.00' COMMENT '权重；一个别名有多条映射时可用来排序',
  `enabled` tinyint NOT NULL DEFAULT '1' COMMENT '1=启用 0=停用',
  `remark` varchar(255) COLLATE utf8mb4_general_ci NOT NULL DEFAULT '' COMMENT '备注：为什么加这条',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_alias_lang` (`alias`,`lang`),
  KEY `idx_canonical` (`canonical`)
) ENGINE=InnoDB AUTO_INCREMENT=11 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='查询归一化别名表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `ssh_connection` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '自增主键',
  `connection_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '连接唯一标识(UUID)',
  `connection_name` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '连接名称',
  `host` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '主机地址',
  `port` int NOT NULL DEFAULT '22' COMMENT '端口号',
  `username` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '用户名',
  `auth_type` tinyint NOT NULL DEFAULT '1' COMMENT '认证类型:1-密码,2-私钥',
  `password` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '密码(加密存储)',
  `private_key` longtext CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci COMMENT '私钥内容(加密存储)',
  `encrypted` tinyint NOT NULL DEFAULT '1' COMMENT '是否加密:0-否,1-是',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '连接状态:0-未连接,1-已连接,2-连接中,3-连接失败',
  `user_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'default' COMMENT '用户ID',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除:0-未删除,1-已删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_connection_id` (`connection_id`),
  KEY `idx_user_id` (`user_id`),
  KEY `idx_status` (`status`),
  KEY `idx_created_at` (`created_at`)
) ENGINE=InnoDB AUTO_INCREMENT=23 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='SSH连接配置表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `ssh_connection_config` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '自增主键',
  `connection_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '关联的连接ID',
  `connect_timeout` int NOT NULL DEFAULT '10' COMMENT '连接超时时间(秒)',
  `keepalive_interval` int NOT NULL DEFAULT '60' COMMENT '保活间隔(秒)',
  `startup_command` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '连接后执行的启动命令',
  `compression` tinyint NOT NULL DEFAULT '0' COMMENT '是否压缩:0-否,1-是',
  `strict_host_key_check` tinyint NOT NULL DEFAULT '1' COMMENT '严格主机密钥检查:0-否,1-是',
  `known_hosts` longtext CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci COMMENT '已知主机密钥列表',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_connection_id` (`connection_id`)
) ENGINE=InnoDB AUTO_INCREMENT=25 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='SSH连接高级配置表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `task_event` (
  `id` varchar(36) COLLATE utf8mb4_general_ci NOT NULL COMMENT '事件 ID',
  `task_id` varchar(36) COLLATE utf8mb4_general_ci NOT NULL COMMENT '任务 ID',
  `type` varchar(32) COLLATE utf8mb4_general_ci NOT NULL COMMENT '事件类型',
  `payload_json` text COLLATE utf8mb4_general_ci COMMENT '事件载荷',
  `created_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_event_task` (`task_id`,`created_at`),
  KEY `idx_event_type` (`type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='任务事件（报告/审计/回放共用）';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `task_evidence` (
  `id` varchar(36) COLLATE utf8mb4_general_ci NOT NULL COMMENT '证据 ID',
  `task_id` varchar(36) COLLATE utf8mb4_general_ci NOT NULL COMMENT '任务 ID',
  `source` varchar(16) COLLATE utf8mb4_general_ci NOT NULL COMMENT 'SSH/METRIC/LOG/KNOWLEDGE/USER',
  `command` text COLLATE utf8mb4_general_ci COMMENT '命令/查询',
  `exit_code` int DEFAULT NULL COMMENT '退出码，非命令来源可空',
  `summary` text COLLATE utf8mb4_general_ci COMMENT '摘要',
  `key_lines` text COLLATE utf8mb4_general_ci COMMENT '关键行，JSON 或换行分隔',
  `confidence` decimal(3,2) DEFAULT NULL COMMENT '置信度',
  `created_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_evidence_task` (`task_id`,`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='任务证据';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `task_report` (
  `id` varchar(36) COLLATE utf8mb4_general_ci NOT NULL COMMENT '报告 ID',
  `task_id` varchar(36) COLLATE utf8mb4_general_ci NOT NULL COMMENT '任务 ID',
  `markdown` longtext COLLATE utf8mb4_general_ci NOT NULL COMMENT 'Markdown 正文',
  `created_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_report_task` (`task_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='任务报告';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `tool_audit` (
  `id` varchar(36) COLLATE utf8mb4_general_ci NOT NULL COMMENT '审计 ID',
  `task_id` varchar(36) COLLATE utf8mb4_general_ci NOT NULL DEFAULT '' COMMENT '任务 ID',
  `change_id` varchar(36) COLLATE utf8mb4_general_ci NOT NULL DEFAULT '' COMMENT '变更单 ID',
  `step_id` varchar(36) COLLATE utf8mb4_general_ci NOT NULL DEFAULT '' COMMENT '步骤 ID',
  `command` text COLLATE utf8mb4_general_ci COMMENT '命令',
  `exit_code` int DEFAULT NULL COMMENT '退出码',
  `executed` tinyint(1) NOT NULL DEFAULT '0' COMMENT '是否执行',
  `created_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_tool_task` (`task_id`),
  KEY `idx_tool_change` (`change_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='工具执行审计';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `verification_result` (
  `id` varchar(36) COLLATE utf8mb4_general_ci NOT NULL COMMENT '结果 ID',
  `change_id` varchar(36) COLLATE utf8mb4_general_ci NOT NULL COMMENT '变更单 ID',
  `check_id` varchar(64) COLLATE utf8mb4_general_ci NOT NULL DEFAULT '' COMMENT '检查项 ID',
  `check_type` varchar(16) COLLATE utf8mb4_general_ci NOT NULL DEFAULT '' COMMENT 'COMMAND/HTTP/METRIC/LOG',
  `target` varchar(512) COLLATE utf8mb4_general_ci NOT NULL DEFAULT '' COMMENT '检查目标',
  `expected` text COLLATE utf8mb4_general_ci COMMENT '期望值',
  `actual` text COLLATE utf8mb4_general_ci COMMENT '实际值',
  `status` varchar(16) COLLATE utf8mb4_general_ci NOT NULL COMMENT 'PASS/FAIL/UNKNOWN',
  `created_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_verify_change` (`change_id`),
  KEY `idx_verify_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='验证结果';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;

