package com.hify.provider.service.connectivity;

import com.hify.provider.entity.Provider;

import java.util.Map;
import java.util.Set;

/**
 * 单个 {@code providerType}（如 openai / anthropic / ollama）的连通性探测策略。
 *
 * <p>策略只负责"如何探测"（URL / 鉴权头 / 响应中模型列表字段名），不负责真正的 HTTP 调用、
 * 计时与错误码翻译——那些公共逻辑统一收敛在 {@code ProviderConnectivityServiceImpl} 中，
 * 避免每个策略各写一遍。
 *
 * <p>新增协议族时只需新增一个实现类（标 {@code @Component}），Spring 自动收集到 Service 的
 * 策略表中，无需改 Service 任何代码。
 */
public interface ProviderConnectivityStrategy {

    /**
     * 此策略覆盖的 {@code provider_type} 取值集合。
     *
     * <p>一个策略可覆盖多个 type（如 openai 与 openai_compatible 共用），但**同一 type 不可被
     * 多个策略同时覆盖**——Service 启动时会校验冲突并抛 {@link IllegalStateException}。
     */
    Set<String> supports();

    /**
     * 根据 {@link Provider} 构造探测请求三要素。
     *
     * @param provider 目标供应商（已确认存在）
     * @return 探测请求；调用方据此发起 GET 并按 {@link ProbeRequest#listFieldName()} 计数模型
     */
    ProbeRequest buildProbe(Provider provider);

    /**
     * 探测请求三要素。
     *
     * @param url           完整请求 URL（含 schema、host、path）
     * @param headers       请求头；无鉴权时传 {@link Map#of()} 而非 null
     * @param listFieldName JSON 顶层中存放模型列表的字段名
     *                      （OpenAI / Anthropic 为 {@code data}，Ollama 为 {@code models}）
     */
    record ProbeRequest(String url, Map<String, String> headers, String listFieldName) {
    }
}
