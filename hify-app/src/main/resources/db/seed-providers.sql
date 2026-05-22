-- ============================================================
-- Hify 种子数据：Provider + ModelConfig + ProviderHealth
--
-- 用途：跳过 ModelConfig 的 Service/Controller 实现，直接在 DB 层准备
--      连通性测试与对话链路调试所需的最小数据集。
--
-- 使用：
--   1. 先确认 schema.sql 已执行（provider / model_config / provider_health 表存在）
--   2. 替换下方占位 API Key（搜索 sk-REPLACE-ME）
--   3. 整段执行
--
-- 清理：DELETE FROM provider WHERE code IN ('deepseek-prod','claude-prod','ollama-local');
--      （CASCADE 不可用，需配合 DELETE FROM model_config / provider_health WHERE provider_id IN (...)）
-- ============================================================

-- ── 1. DeepSeek（openai_compatible，Bearer）─────────────
INSERT INTO provider (code, name, provider_type, base_url, auth_type, auth_config, extra_config, enabled, sort_order, remark)
VALUES ('deepseek-prod',
        'DeepSeek 生产',
        'openai_compatible',
        'https://api.deepseek.com',
        'BEARER_TOKEN',
        '{"apiKey":"sk-REPLACE-ME-DEEPSEEK"}',
        '{}',
        1, 10, '国内访问，性价比首选');
SET @deepseek_id = LAST_INSERT_ID();

INSERT INTO model_config
    (provider_id, code, name, model_type, context_length, max_tokens, temperature,
     supports_stream, supports_tools, supports_vision, supports_json,
     input_price_per_1k, output_price_per_1k, enabled, sort_order)
VALUES
    (@deepseek_id, 'deepseek-chat',  'DeepSeek V3 对话', 1, 65536, 4096, 0.70, 1, 1, 0, 1, 0.001000, 0.002000, 1, 10),
    (@deepseek_id, 'deepseek-coder', 'DeepSeek Coder',  1, 65536, 4096, 0.30, 1, 1, 0, 1, 0.001000, 0.002000, 1, 20);

INSERT INTO provider_health (provider_id, status, latency_ms, last_error_code, last_error_message, fail_count)
VALUES (@deepseek_id, 'UNKNOWN', 0, '', '', 0);


-- ── 2. Anthropic Claude（API_KEY_HEADER）──────────────
INSERT INTO provider (code, name, provider_type, base_url, auth_type, auth_config, extra_config, enabled, sort_order, remark)
VALUES ('claude-prod',
        'Claude 海外',
        'anthropic',
        'https://api.anthropic.com',
        'API_KEY_HEADER',
        '{"apiKey":"sk-REPLACE-ME-CLAUDE","headerName":"x-api-key"}',
        '{"anthropic-version":"2023-06-01"}',
        1, 20, 'Agent / Tool Use 首选');
SET @claude_id = LAST_INSERT_ID();

INSERT INTO model_config
    (provider_id, code, name, model_type, context_length, max_tokens, temperature,
     supports_stream, supports_tools, supports_vision, supports_json,
     input_price_per_1k, output_price_per_1k, enabled, sort_order)
VALUES
    (@claude_id, 'claude-opus-4-5',    'Claude Opus 4.5',   1, 200000, 8192, 0.70, 1, 1, 1, 0, 0.015000, 0.075000, 1, 10),
    (@claude_id, 'claude-sonnet-4-5',  'Claude Sonnet 4.5', 1, 200000, 8192, 0.70, 1, 1, 1, 0, 0.003000, 0.015000, 1, 20),
    (@claude_id, 'claude-haiku-4-5',   'Claude Haiku 4.5',  1, 200000, 8192, 0.70, 1, 1, 1, 0, 0.000800, 0.004000, 1, 30);

INSERT INTO provider_health (provider_id, status, latency_ms, last_error_code, last_error_message, fail_count)
VALUES (@claude_id, 'UNKNOWN', 0, '', '', 0);


-- ── 3. Ollama 本地（NONE，无认证）─────────────────────
INSERT INTO provider (code, name, provider_type, base_url, auth_type, auth_config, extra_config, enabled, sort_order, remark)
VALUES ('ollama-local',
        '本地 Ollama',
        'ollama',
        'http://localhost:11434',
        'NONE',
        '{}',
        '{}',
        1, 30, '本地推理，离线/隐私场景');
SET @ollama_id = LAST_INSERT_ID();

INSERT INTO model_config
    (provider_id, code, name, model_type, context_length, max_tokens, temperature,
     supports_stream, supports_tools, supports_vision, supports_json,
     input_price_per_1k, output_price_per_1k, enabled, sort_order)
VALUES
    (@ollama_id, 'qwen2.5:7b', 'Qwen 2.5 7B', 1, 32768, 2048, 0.70, 1, 1, 0, 0, 0, 0, 1, 10),
    (@ollama_id, 'llama3.1:8b', 'Llama 3.1 8B', 1, 8192,  2048, 0.70, 1, 0, 0, 0, 0, 0, 1, 20);

INSERT INTO provider_health (provider_id, status, latency_ms, last_error_code, last_error_message, fail_count)
VALUES (@ollama_id, 'UNKNOWN', 0, '', '', 0);


-- ── 验证 ──────────────────────────────────────────────
-- SELECT p.id, p.code, p.name, p.provider_type, p.enabled,
--        (SELECT COUNT(*) FROM model_config m WHERE m.provider_id = p.id AND m.deleted = 0) AS model_count,
--        h.status AS health_status
-- FROM provider p
-- LEFT JOIN provider_health h ON h.provider_id = p.id AND h.deleted = 0
-- WHERE p.deleted = 0
-- ORDER BY p.sort_order, p.id;
