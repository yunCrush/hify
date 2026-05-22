-- ============================================================
-- Hify 业务表 DDL
-- 适用：MySQL 8.x
-- 约定（CLAUDE.md 4.1 / 4.2）：
--   · 主键 id BIGINT 自增
--   · 时间字段 DATETIME(3)
--   · 逻辑删除 deleted TINYINT(1) 默认 0
--   · 所有字段 NOT NULL，默认值为空字符串 / 0
--   · 字符集 utf8mb4，排序规则 utf8mb4_unicode_ci
--   · 索引命名 idx_/uk_，组合索引必须包含 deleted
--   · 不建数据库级外键约束（FK）
-- ============================================================

-- ── 1. provider：LLM 供应商实例 ──────────────────────────
-- 设计要点：
--   · provider_type 与 auth_type 拆分为两个独立字段（协议 vs 鉴权正交，避免枚举爆炸）
--   · auth_config / extra_config 用 TEXT JSON 兜底协议差异（Anthropic anthropic-version、Azure api-version 等）
--   · auth_config 需在 Service 层 AES-256-GCM 加密后落库；返回前端时尾 4 位脱敏
CREATE TABLE IF NOT EXISTS provider (
    id              BIGINT          NOT NULL AUTO_INCREMENT                                       COMMENT '主键',
    code            VARCHAR(64)     NOT NULL DEFAULT ''                                           COMMENT '业务编码（slug，唯一），如 openai-prod / deepseek-prod',
    name            VARCHAR(128)    NOT NULL DEFAULT ''                                           COMMENT '展示名称（用户别名，如"公司 OpenAI 账号"）',
    provider_type   VARCHAR(32)     NOT NULL DEFAULT ''                                           COMMENT '协议族：openai_compatible/anthropic/gemini/ollama',
    base_url        VARCHAR(512)    NOT NULL DEFAULT ''                                           COMMENT 'API Base URL',
    auth_type       VARCHAR(32)     NOT NULL DEFAULT ''                                           COMMENT '鉴权方式：BEARER_TOKEN/API_KEY_HEADER/QUERY_PARAM/CUSTOM_HEADERS/NONE',
    auth_config     TEXT            NOT NULL                                                      COMMENT '鉴权配置 JSON（加密存储），如 {"apiKey":"***","headerName":"x-api-key"}',
    extra_config    TEXT            NOT NULL                                                      COMMENT '协议特有配置 JSON，如 {"anthropic-version":"2023-06-01"}',
    enabled         TINYINT(1)      NOT NULL DEFAULT 1                                            COMMENT '是否启用：0否 1是',
    sort_order      INT             NOT NULL DEFAULT 0                                            COMMENT '排序值，升序',
    remark          VARCHAR(512)    NOT NULL DEFAULT ''                                           COMMENT '备注',
    created_at      DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)                         COMMENT '创建时间',
    updated_at      DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    deleted         TINYINT(1)      NOT NULL DEFAULT 0                                            COMMENT '逻辑删除：0未删 1已删',
    PRIMARY KEY (id),
    UNIQUE INDEX uk_provider_code (code, deleted),
    UNIQUE INDEX uk_provider_name (name, deleted),
    INDEX idx_provider_type (provider_type, enabled, deleted)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = 'LLM 模型供应商实例';

-- alter @ 2026-05-21：provider.name 唯一性下沉到 DB 层，应用层 GlobalExceptionHandler 翻译 DuplicateKeyException 为 PROVIDER_NAME_DUPLICATE
ALTER TABLE provider ADD UNIQUE INDEX uk_provider_name (name, deleted);


-- ── 2. model_config：Provider 下的模型清单 ──────────────
-- 设计要点：
--   · 与 provider 1:N；同一 provider 下 code 唯一
--   · 能力位拆为独立 TINYINT 列（沿用既有 supports_stream/supports_tools 风格），SQL 过滤友好
--   · 价格字段一期可不填（默认 0 表示未填），后续做 Token 成本统计无需 DDL 变更
CREATE TABLE IF NOT EXISTS model_config (
    id                  BIGINT          NOT NULL AUTO_INCREMENT                                   COMMENT '主键',
    provider_id         BIGINT          NOT NULL DEFAULT 0                                        COMMENT '所属 provider.id',
    code                VARCHAR(128)    NOT NULL DEFAULT ''                                       COMMENT '模型代码（供应商 API 中的真实 id）：gpt-4o / claude-3-5-sonnet 等',
    name                VARCHAR(128)    NOT NULL DEFAULT ''                                       COMMENT '展示名称',
    model_type          TINYINT(4)      NOT NULL DEFAULT 1                                        COMMENT '类型：1对话 2嵌入 3重排',
    context_length      INT             NOT NULL DEFAULT 4096                                     COMMENT '上下文窗口长度（token）',
    max_tokens          INT             NOT NULL DEFAULT 2048                                     COMMENT '默认输出最大 token',
    temperature         DECIMAL(3,2)    NOT NULL DEFAULT 0.70                                     COMMENT '默认温度',
    supports_stream     TINYINT(1)      NOT NULL DEFAULT 1                                        COMMENT '是否支持流式输出',
    supports_tools      TINYINT(1)      NOT NULL DEFAULT 0                                        COMMENT '是否支持函数调用',
    supports_vision     TINYINT(1)      NOT NULL DEFAULT 0                                        COMMENT '是否支持视觉输入',
    supports_json       TINYINT(1)      NOT NULL DEFAULT 0                                        COMMENT '是否支持 JSON 模式',
    input_price_per_1k  DECIMAL(10,6)   NOT NULL DEFAULT 0                                        COMMENT '输入价（每 1K tokens，0=未填）',
    output_price_per_1k DECIMAL(10,6)   NOT NULL DEFAULT 0                                        COMMENT '输出价（每 1K tokens，0=未填）',
    enabled             TINYINT(1)      NOT NULL DEFAULT 1                                        COMMENT '是否启用',
    sort_order          INT             NOT NULL DEFAULT 0                                        COMMENT '排序值，升序',
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    deleted             TINYINT(1)      NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE INDEX uk_model_config_provider_code (provider_id, code, deleted),
    INDEX idx_model_config_provider (provider_id, enabled, deleted),
    INDEX idx_model_config_type (model_type, enabled, deleted)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '模型配置';


-- ── 3. provider_health：供应商健康状态（与 provider 1:1，独立表避免与配置缓存冲突）─
CREATE TABLE IF NOT EXISTS provider_health (
    id                      BIGINT          NOT NULL AUTO_INCREMENT                               COMMENT '主键',
    provider_id             BIGINT          NOT NULL DEFAULT 0                                    COMMENT 'provider.id',
    status                  VARCHAR(16)     NOT NULL DEFAULT 'UNKNOWN'                            COMMENT '状态：UNKNOWN/UP/DOWN',
    last_check_at           DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)                 COMMENT '上次检测时间（成功/失败均更新）',
    last_success_at         DATETIME(3)     NULL DEFAULT NULL                                     COMMENT '上次成功探测时间；从未成功过为 NULL',
    latency_ms              INT             NOT NULL DEFAULT 0                                    COMMENT '上次连通测试延迟（毫秒）',
    last_error_code         VARCHAR(32)     NOT NULL DEFAULT ''                                   COMMENT '失败分类：auth/network/timeout/quota',
    last_error_message      VARCHAR(512)    NOT NULL DEFAULT ''                                   COMMENT '失败原因摘要',
    fail_count              INT             NOT NULL DEFAULT 0                                    COMMENT '连续失败次数（达 3 标记 DOWN，成功时归零）',
    created_at              DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at              DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    deleted                 TINYINT(1)      NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE INDEX uk_provider_health_provider (provider_id, deleted),
    INDEX idx_provider_health_status (status, deleted)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '供应商健康状态';

-- alter @ 2026-05-21：扩展 provider_health 以支持定时健康检查任务（状态收敛为 UP/DOWN，新增 last_success_at，consecutive_failures 改名为更通用的 fail_count）
ALTER TABLE provider_health MODIFY COLUMN status VARCHAR(16) NOT NULL DEFAULT 'UNKNOWN' COMMENT '状态：UNKNOWN/UP/DOWN';
ALTER TABLE provider_health CHANGE COLUMN consecutive_failures fail_count INT NOT NULL DEFAULT 0 COMMENT '连续失败次数（达 3 标记 DOWN，成功时归零）';
ALTER TABLE provider_health ADD COLUMN last_success_at DATETIME(3) NULL DEFAULT NULL COMMENT '上次成功探测时间；从未成功过为 NULL' AFTER last_check_at;


-- ── 4. mcp_server：MCP 服务注册 ─────────────────────────
CREATE TABLE IF NOT EXISTS mcp_server (
    id              BIGINT          NOT NULL AUTO_INCREMENT                                       COMMENT '主键',
    code            VARCHAR(64)     NOT NULL DEFAULT ''                                           COMMENT 'MCP server 唯一代码',
    name            VARCHAR(128)    NOT NULL DEFAULT ''                                           COMMENT '展示名称',
    description     VARCHAR(512)    NOT NULL DEFAULT ''                                           COMMENT '描述',
    transport       TINYINT(4)      NOT NULL DEFAULT 1                                            COMMENT '传输类型：1stdio 2sse 3http',
    endpoint        VARCHAR(512)    NOT NULL DEFAULT ''                                           COMMENT 'URL（sse/http）或命令行（stdio）',
    headers         TEXT            NOT NULL                                                      COMMENT 'HTTP 自定义请求头（JSON 字符串）',
    auth_token      VARCHAR(512)    NOT NULL DEFAULT ''                                           COMMENT '鉴权 token（建议加密存储）',
    timeout_ms      INT             NOT NULL DEFAULT 30000                                        COMMENT '调用超时（毫秒）',
    enabled         TINYINT(1)      NOT NULL DEFAULT 1,
    sort_order      INT             NOT NULL DEFAULT 0,
    created_at      DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at      DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    deleted         TINYINT(1)      NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE INDEX uk_mcp_server_code (code, deleted)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = 'MCP 服务注册表';


-- ── 5. agent：Agent 配置 ────────────────────────────────
CREATE TABLE IF NOT EXISTS agent (
    id              BIGINT          NOT NULL AUTO_INCREMENT                                       COMMENT '主键',
    code            VARCHAR(64)     NOT NULL DEFAULT ''                                           COMMENT 'Agent 唯一代码',
    name            VARCHAR(128)    NOT NULL DEFAULT '',
    description     VARCHAR(512)    NOT NULL DEFAULT '',
    avatar          VARCHAR(512)    NOT NULL DEFAULT ''                                           COMMENT '头像 URL',
    agent_type      TINYINT(4)      NOT NULL DEFAULT 1                                            COMMENT '类型：1普通对话 2ReAct 3工作流驱动',
    model_id        BIGINT          NOT NULL DEFAULT 0                                            COMMENT '绑定的 model_config.id',
    system_prompt   TEXT            NOT NULL                                                      COMMENT '系统提示词',
    temperature     DECIMAL(3,2)    NOT NULL DEFAULT 0.70                                         COMMENT '温度（覆盖 model 默认）',
    max_tokens      INT             NOT NULL DEFAULT 2048                                         COMMENT '输出最大 token（覆盖 model 默认）',
    context_window  INT             NOT NULL DEFAULT 10                                           COMMENT '上下文消息保留数量',
    enabled         TINYINT(1)      NOT NULL DEFAULT 1,
    created_by      BIGINT          NOT NULL DEFAULT 0                                            COMMENT '创建人 user.id',
    created_at      DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at      DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    deleted         TINYINT(1)      NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE INDEX uk_agent_code (code, deleted),
    INDEX idx_agent_model (model_id, enabled, deleted),
    INDEX idx_agent_creator (created_by, deleted)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = 'Agent 配置';


-- ── 6. agent_tool：Agent ↔ MCP 工具绑定 ────────────────
CREATE TABLE IF NOT EXISTS agent_tool (
    id              BIGINT          NOT NULL AUTO_INCREMENT                                       COMMENT '主键',
    agent_id        BIGINT          NOT NULL DEFAULT 0                                            COMMENT 'agent.id',
    mcp_server_id   BIGINT          NOT NULL DEFAULT 0                                            COMMENT 'mcp_server.id',
    tool_name       VARCHAR(128)    NOT NULL DEFAULT ''                                           COMMENT 'MCP server 暴露的具体工具名',
    enabled         TINYINT(1)      NOT NULL DEFAULT 1,
    created_at      DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at      DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    deleted         TINYINT(1)      NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE INDEX uk_agent_tool_unique (agent_id, mcp_server_id, tool_name, deleted),
    INDEX idx_agent_tool_server (mcp_server_id, deleted)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = 'Agent 与 MCP 工具绑定关系';


-- ── 7. chat_session：对话会话 ──────────────────────────
CREATE TABLE IF NOT EXISTS chat_session (
    id                  BIGINT          NOT NULL AUTO_INCREMENT                                   COMMENT '主键',
    user_id             BIGINT          NOT NULL DEFAULT 0                                        COMMENT '所属用户 ID',
    agent_id            BIGINT          NOT NULL DEFAULT 0                                        COMMENT '关联 agent.id',
    title               VARCHAR(255)    NOT NULL DEFAULT ''                                       COMMENT '会话标题（首条消息或自动生成）',
    last_message_at     DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)                     COMMENT '最后一条消息时间，用于会话列表排序',
    message_count       INT             NOT NULL DEFAULT 0                                        COMMENT '消息总数',
    total_tokens        BIGINT          NOT NULL DEFAULT 0                                        COMMENT '累计消耗的 token',
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    deleted             TINYINT(1)      NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    INDEX idx_chat_session_user_recent (user_id, last_message_at, deleted),
    INDEX idx_chat_session_agent (agent_id, deleted)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '对话会话';


-- ── 8. chat_message：对话消息（大表，游标分页）─────────
CREATE TABLE IF NOT EXISTS chat_message (
    id              BIGINT          NOT NULL AUTO_INCREMENT                                       COMMENT '主键',
    session_id      BIGINT          NOT NULL DEFAULT 0                                            COMMENT 'chat_session.id',
    role            TINYINT(4)      NOT NULL DEFAULT 0                                            COMMENT '角色：0系统 1用户 2助手 3工具',
    content         TEXT            NOT NULL                                                      COMMENT '消息内容',
    tool_calls      TEXT            NOT NULL                                                      COMMENT '工具调用记录（JSON 字符串）',
    token_count     INT             NOT NULL DEFAULT 0                                            COMMENT '本条消息消耗的 token',
    model_used      VARCHAR(128)    NOT NULL DEFAULT ''                                           COMMENT '生成此消息使用的模型代码',
    finish_reason   VARCHAR(32)     NOT NULL DEFAULT ''                                           COMMENT 'stop/length/tool_calls/error',
    elapsed_ms      INT             NOT NULL DEFAULT 0                                            COMMENT 'LLM 调用耗时（毫秒）',
    created_at      DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at      DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    deleted         TINYINT(1)      NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    -- 核心索引：覆盖游标分页（CLAUDE.md 4.4）
    INDEX idx_chat_message_session (session_id, id, deleted)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '对话消息（大表，游标分页）';


-- ── DEMO：架构验证用演示表，验证完整 Controller→Service→Mapper 链路 ────
-- 业务功能稳定后可删除：DROP TABLE demo_item;
CREATE TABLE IF NOT EXISTS demo_item (
    id          BIGINT          NOT NULL AUTO_INCREMENT                                       COMMENT '主键',
    name        VARCHAR(128)    NOT NULL DEFAULT ''                                           COMMENT '名称',
    status      TINYINT(4)      NOT NULL DEFAULT 0                                            COMMENT '状态：0待处理 1处理中 2完成',
    created_at  DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)                         COMMENT '创建时间',
    updated_at  DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    deleted     TINYINT(1)      NOT NULL DEFAULT 0                                            COMMENT '逻辑删除',
    PRIMARY KEY (id),
    INDEX idx_demo_item_status (status, deleted)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '架构验证用演示表';
