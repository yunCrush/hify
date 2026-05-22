package com.hify.common.resilience;

import com.hify.common.exception.LlmApiException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.function.Supplier;

/**
 * LLM 熔断器服务。
 *
 * <p>按 providerName 管理独立熔断器实例（由 {@link CircuitBreakerRegistry} 保证线程安全的懒加载）。
 *
 * <p>重试策略：
 * <ul>
 *   <li>TIMEOUT：重试 2 次，间隔 1s
 *   <li>RATE_LIMITED：退避重试（2s、4s）
 *   <li>AUTH_FAILED：不重试
 * </ul>
 */
@Slf4j
@Component
public class CircuitBreakerService {

    private final CircuitBreakerRegistry registry;

    /**
     * 超时重试：最多 3 次尝试（初始 1 次 + 重试 2 次），间隔 1s，
     * 仅对 {@link LlmApiException.ErrorType#TIMEOUT} 生效。
     */
    private final Retry timeoutRetry = Retry.of("llm-timeout-retry",
            RetryConfig.custom()
                    .maxAttempts(3)
                    .waitDuration(Duration.ofSeconds(1))
                    .retryOnException(e -> e instanceof LlmApiException
                            && ((LlmApiException) e).getErrorType() == LlmApiException.ErrorType.TIMEOUT)
                    .build());

    /**
     * 限流退避重试：最多 3 次尝试，指数退避（2s → 4s），
     * 仅对 {@link LlmApiException.ErrorType#RATE_LIMITED} 生效。
     */
    private final Retry rateLimitedRetry = Retry.of("llm-rate-limited-retry",
            RetryConfig.custom()
                    .maxAttempts(3)
                    .intervalFunction(attempt -> attempt == 1 ? 2_000L : 4_000L)
                    .retryOnException(e -> e instanceof LlmApiException
                            && ((LlmApiException) e).getErrorType() == LlmApiException.ErrorType.RATE_LIMITED)
                    .build());

    public CircuitBreakerService(CircuitBreakerRegistry registry) {
        this.registry = registry;
        registerRetryEventListeners();
    }

    /**
     * 按 providerName 获取（或创建）熔断器实例，使用注册表中的默认配置。
     *
     * @param providerName 供应商标识，如 "openai"、"claude"
     * @return 对应的 CircuitBreaker 实例
     */
    public CircuitBreaker getCircuitBreaker(String providerName) {
        return registry.circuitBreaker(providerName, "llm-default");
    }

    /**
     * 仅熔断器保护（无重试）。适用于认证测试等不应重试的操作。
     *
     * @param providerName 供应商标识
     * @param supplier     待执行逻辑
     * @throws LlmApiException           来自 supplier 的 LLM 异常
     * @throws io.github.resilience4j.circuitbreaker.CallNotPermittedException 熔断器打开时
     */
    public <T> T execute(String providerName, Supplier<T> supplier) {
        CircuitBreaker cb = registry.circuitBreaker(providerName, "llm-default");
        return CircuitBreaker.decorateSupplier(cb, supplier).get();
    }

    /**
     * 熔断器 + 重试保护。
     *
     * <p>执行顺序：rateLimitedRetry → timeoutRetry → CircuitBreaker → supplier。
     * 每次重试都经过熔断器检查，熔断器打开时直接拒绝而不发出实际请求。
     *
     * @param providerName 供应商标识
     * @param supplier     待执行逻辑
     * @throws LlmApiException AUTH_FAILED / UNKNOWN 直接传播，不重试
     */
    public <T> T executeWithRetry(String providerName, Supplier<T> supplier) {
        CircuitBreaker cb = registry.circuitBreaker(providerName, "llm-default");
        Supplier<T> withCb             = CircuitBreaker.decorateSupplier(cb, supplier);
        Supplier<T> withTimeoutRetry   = Retry.decorateSupplier(timeoutRetry, withCb);
        Supplier<T> withRateLimitRetry = Retry.decorateSupplier(rateLimitedRetry, withTimeoutRetry);
        return withRateLimitRetry.get();
    }

    private void registerRetryEventListeners() {
        timeoutRetry.getEventPublisher().onRetry(e ->
                log.warn("[Resilience4j] TIMEOUT retry attempt={} cause={}",
                        e.getNumberOfRetryAttempts(), e.getLastThrowable().getMessage()));

        rateLimitedRetry.getEventPublisher().onRetry(e ->
                log.warn("[Resilience4j] RATE_LIMITED retry attempt={} cause={}",
                        e.getNumberOfRetryAttempts(), e.getLastThrowable().getMessage()));
    }
}
