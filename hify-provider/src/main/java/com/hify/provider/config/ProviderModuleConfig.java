package com.hify.provider.config;

import org.springframework.context.annotation.Configuration;

/**
 * Provider 模块配置类，预留给模块内 @Bean 定义。
 *
 * <p>典型用途：
 * <ul>
 *   <li>OkHttpClient（独立 LLM 调用客户端）</li>
 *   <li>llmStreamExecutor / llmSyncExecutor（LLM 专用线程池）</li>
 *   <li>Resilience4j 各供应商熔断器配置</li>
 * </ul>
 */
@Configuration
public class ProviderModuleConfig {
}
