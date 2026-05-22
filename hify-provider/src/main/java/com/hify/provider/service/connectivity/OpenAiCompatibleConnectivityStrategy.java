package com.hify.provider.service.connectivity;

import com.hify.provider.entity.Provider;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;

/**
 * OpenAI 协议族（包括官方 OpenAI 与 DeepSeek / Qwen 等兼容服务）的连通性策略。
 *
 * <p>探测端点固定 {@code GET {baseUrl}/v1/models}，Bearer Token 鉴权，响应顶层 {@code data} 数组为模型列表。
 */
@Component
public class OpenAiCompatibleConnectivityStrategy extends AbstractProviderConnectivityStrategy {

    private static final Set<String> SUPPORTED_TYPES = Set.of("openai", "openai_compatible");

    @Override
    public Set<String> supports() {
        return SUPPORTED_TYPES;
    }

    @Override
    public ProbeRequest buildProbe(Provider provider) {
        String url = trimTrailingSlash(provider.getBaseUrl()) + "/v1/models";
        Map<String, String> headers = Map.of("Authorization", "Bearer " + readApiKey(provider));
        return new ProbeRequest(url, headers, "data");
    }
}
