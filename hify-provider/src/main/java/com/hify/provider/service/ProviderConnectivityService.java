package com.hify.provider.service;

import com.hify.provider.dto.resp.ConnectionTestResult;

/**
 * Provider 连通性测试服务。
 *
 * <p>按 {@code provider.providerType} 分发到不同协议的探测逻辑：
 * <ul>
 *   <li>{@code openai} / {@code openai_compatible}：{@code GET /v1/models}，{@code Authorization: Bearer <key>}</li>
 *   <li>{@code anthropic}：{@code GET /v1/models}，{@code x-api-key: <key>} + {@code anthropic-version: ...}</li>
 *   <li>{@code ollama}：{@code GET /api/tags}，无认证</li>
 * </ul>
 *
 * <p>探测路径不复用对话路径的长超时，统一限制为 10 秒（{@link com.hify.common.http.LlmHttpClient#get}）。
 */
public interface ProviderConnectivityService {

    /**
     * 测试指定 Provider 的连通性。
     *
     * @param providerId Provider 主键
     * @return 测试结果（无论网络/认证失败均以 {@link ConnectionTestResult#fail} 形式返回，不抛异常）
     * @throws com.hify.common.exception.BizException 仅在 providerId 不存在时抛 {@link com.hify.common.exception.ErrorCode#PROVIDER_NOT_FOUND}
     */
    ConnectionTestResult test(Long providerId);
}
