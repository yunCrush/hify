package com.hify.provider.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hify.common.exception.BizException;
import com.hify.common.exception.ErrorCode;
import com.hify.common.exception.LlmApiException;
import com.hify.common.http.LlmHttpClient;
import com.hify.provider.dto.resp.ConnectionTestResult;
import com.hify.provider.entity.Provider;
import com.hify.provider.mapper.ProviderMapper;
import com.hify.provider.service.ProviderConnectivityService;
import com.hify.provider.service.connectivity.ProviderConnectivityStrategy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * {@link ProviderConnectivityService} 实现。
 *
 * <p>「按 providerType 分发」的差异已抽到 {@link ProviderConnectivityStrategy} 策略族里——
 * 每个协议族（OpenAI / Anthropic / Ollama / …）是一个 {@code @Component} 实现类。本 Service 只剩
 * 三件事：根据 type 查策略、调用策略拼出 ProbeRequest、用统一的 HTTP 通道发起请求并解析结果。
 *
 * <p>新增协议族不需要改本类——加一个 {@code @Component} 策略类即可。
 */
@Slf4j
@Service
public class ProviderConnectivityServiceImpl implements ProviderConnectivityService {

    /** 连通性探测超时（秒）——比对话路径短得多，避免拖累前端 UI */
    private static final int TIMEOUT_SECONDS = 10;

    private final ProviderMapper providerMapper;
    private final LlmHttpClient llmHttpClient;
    private final ObjectMapper objectMapper;

    /** providerType → 对应策略；启动时由构造函数依据 Spring 注入的策略列表打平生成 */
    private final Map<String, ProviderConnectivityStrategy> strategyByType;

    public ProviderConnectivityServiceImpl(ProviderMapper providerMapper,
                                           LlmHttpClient llmHttpClient,
                                           ObjectMapper objectMapper,
                                           List<ProviderConnectivityStrategy> strategies) {
        this.providerMapper = providerMapper;
        this.llmHttpClient = llmHttpClient;
        this.objectMapper = objectMapper;
        this.strategyByType = buildStrategyMap(strategies);
    }

    @Override
    public ConnectionTestResult test(Long providerId) {
        Provider provider = providerMapper.selectById(providerId);
        if (provider == null) {
            throw new BizException(ErrorCode.PROVIDER_NOT_FOUND, "Provider 不存在: id=" + providerId);
        }
        String type = provider.getProviderType();
        ProviderConnectivityStrategy strategy = strategyByType.get(type == null ? "" : type);
        if (strategy == null) {
            return ConnectionTestResult.fail(0, "暂不支持的协议类型: " + type);
        }
        return invoke(strategy.buildProbe(provider));
    }

    // ── 公共调用与解析 ────────────────────────────────────────

    /** 发起 GET 请求并解析模型数量；所有 type 共用此通道，避免每个策略各写一遍 HTTP / 计时 / 错误码 */
    private ConnectionTestResult invoke(ProviderConnectivityStrategy.ProbeRequest probe) {
        long start = System.currentTimeMillis();
        try {
            String body = llmHttpClient.get(probe.url(), probe.headers(), TIMEOUT_SECONDS);
            long latency = System.currentTimeMillis() - start;
            JsonNode root = objectMapper.readTree(body == null ? "" : body);
            int count = root.path(probe.listFieldName()).size();
            return ConnectionTestResult.ok(latency, count);
        } catch (LlmApiException e) {
            long latency = System.currentTimeMillis() - start;
            return ConnectionTestResult.fail(latency, formatLlmError(e));
        } catch (Exception e) {
            long latency = System.currentTimeMillis() - start;
            log.warn("[连通性测试] 响应解析失败 url={}, err={}", probe.url(), e.getMessage());
            return ConnectionTestResult.fail(latency, "响应解析失败: " + e.getMessage());
        }
    }

    private String formatLlmError(LlmApiException e) {
        return switch (e.getErrorType()) {
            case TIMEOUT -> "请求超时（>" + TIMEOUT_SECONDS + "s）";
            case AUTH_FAILED -> "认证失败（HTTP 401），请检查 API Key";
            case RATE_LIMITED -> "请求频率超限（HTTP 429）";
            case UNKNOWN -> e.getHttpStatus() > 0
                    ? "HTTP " + e.getHttpStatus() + ": " + e.getMessage()
                    : "请求失败: " + e.getMessage();
        };
    }

    // ── 策略表构建 ────────────────────────────────────────────

    /**
     * 把 Spring 注入的策略列表打平为 {@code type → strategy} 查表。
     * 同一 type 被多个策略覆盖时立刻抛 {@link IllegalStateException}，避免启动后默默走错策略。
     */
    private static Map<String, ProviderConnectivityStrategy> buildStrategyMap(
            List<ProviderConnectivityStrategy> strategies) {
        Map<String, ProviderConnectivityStrategy> map = new HashMap<>();
        for (ProviderConnectivityStrategy s : strategies) {
            for (String type : s.supports()) {
                ProviderConnectivityStrategy prev = map.putIfAbsent(type, s);
                if (prev != null) {
                    throw new IllegalStateException(
                            "providerType=" + type + " 被多个连通性策略覆盖: "
                                    + prev.getClass().getSimpleName() + " 与 " + s.getClass().getSimpleName()
                    );
                }
            }
        }
        return Map.copyOf(map);
    }
}
