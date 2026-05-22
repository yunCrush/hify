package com.hify.common.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 全局错误码，四位数字按模块分段。
 * 1000-1999 通用 | 2000-2999 Provider | 3000-3999 Agent
 * 4000-4999 Chat | 5000-5999 MCP | 6000-6999 Workflow | 7000-7999 Knowledge
 */
@Getter
@RequiredArgsConstructor
public enum ErrorCode {

    // ── 通用 ──────────────────────────────────────────
    PARAM_INVALID(1001, "参数校验失败"),
    UNAUTHORIZED(1002, "未登录或登录已过期"),
    FORBIDDEN(1003, "无操作权限"),
    NOT_FOUND(1004, "资源不存在"),
    PAGE_LIMIT_EXCEEDED(1005, "分页偏移量超过上限 10000"),
    SYSTEM_ERROR(1999, "系统内部错误"),

    // ── Provider ──────────────────────────────────────
    PROVIDER_NOT_FOUND(2001, "模型供应商不存在"),
    PROVIDER_CONNECT_FAIL(2002, "模型供应商连接失败"),
    PROVIDER_AUTH_FAIL(2003, "模型供应商认证失败，请检查 API Key"),
    PROVIDER_QUOTA_EXCEEDED(2004, "模型供应商账户余额不足"),
    PROVIDER_RATE_LIMITED(2005, "模型供应商请求频率超限"),
    PROVIDER_NAME_DUPLICATE(2006, "模型供应商名称已存在"),
    PROVIDER_CODE_DUPLICATE(2007, "模型供应商编码已存在"),

    // ── Agent ─────────────────────────────────────────
    AGENT_NOT_FOUND(3001, "Agent 不存在"),

    // ── Chat ──────────────────────────────────────────
    CONVERSATION_NOT_FOUND(4001, "会话不存在"),
    LLM_STREAM_ERROR(4002, "流式输出异常"),

    // ── MCP ───────────────────────────────────────────
    MCP_TOOL_NOT_FOUND(5001, "工具不存在"),
    MCP_TOOL_EXEC_FAIL(5002, "工具执行失败"),

    // ── Workflow ──────────────────────────────────────
    WORKFLOW_NOT_FOUND(6001, "工作流不存在"),
    WORKFLOW_CONFIG_INVALID(6002, "工作流配置非法"),

    // ── Knowledge ────────────────────────────────────
    KNOWLEDGE_BASE_NOT_FOUND(7001, "知识库不存在"),
    DOCUMENT_PARSE_FAIL(7002, "文档解析失败");

    private final int code;
    private final String message;
}
