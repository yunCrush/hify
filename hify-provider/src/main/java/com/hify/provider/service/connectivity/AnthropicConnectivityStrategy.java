package com.hify.provider.service.connectivity;

import com.hify.provider.entity.Provider;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;

/**
 * Anthropic Claude 协议的连通性策略。
 *
 * <p>探测端点 {@code GET {baseUrl}/v1/models}，鉴权方式与 OpenAI 不同——使用 {@code x-api-key} 头携带
 * 密钥，并要求 {@code anthropic-version} 头（默认 2023-06-01，可在 provider 的 extraConfig 覆盖）。
 * 响应顶层 {@code data} 数组为模型列表。
 */
@Component
public class AnthropicConnectivityStrategy extends AbstractProviderConnectivityStrategy {

    /** Anthropic API 版本头默认值；provider.extraConfig 未指定时回退到此值 */
    private static final String DEFAULT_ANTHROPIC_VERSION = "2023-06-01";

    private static final String EXTRA_KEY_VERSION = "anthropic-version";

    @Override
    public Set<String> supports() {
        return Set.of("anthropic");
    }

    @Override
    public ProbeRequest buildProbe(Provider provider) {
        String url = trimTrailingSlash(provider.getBaseUrl()) + "/v1/models";
        Map<String, String> headers = Map.of(
                "x-api-key", readApiKey(provider),
                "anthropic-version", readExtraString(provider, EXTRA_KEY_VERSION, DEFAULT_ANTHROPIC_VERSION)
        );
        return new ProbeRequest(url, headers, "data");
    }
}
