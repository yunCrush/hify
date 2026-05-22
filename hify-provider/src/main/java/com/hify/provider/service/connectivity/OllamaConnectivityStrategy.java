package com.hify.provider.service.connectivity;

import com.hify.provider.entity.Provider;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;

/**
 * Ollama 本地推理服务的连通性策略。
 *
 * <p>探测端点 {@code GET {baseUrl}/api/tags}，无鉴权（本地访问），响应顶层 {@code models} 数组为已加载模型列表。
 */
@Component
public class OllamaConnectivityStrategy extends AbstractProviderConnectivityStrategy {

    @Override
    public Set<String> supports() {
        return Set.of("ollama");
    }

    @Override
    public ProbeRequest buildProbe(Provider provider) {
        String url = trimTrailingSlash(provider.getBaseUrl()) + "/api/tags";
        return new ProbeRequest(url, Map.of(), "models");
    }
}
