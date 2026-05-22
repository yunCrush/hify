package com.hify.common.config;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.annotation.PropertyAccessor;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.jsontype.impl.LaissezFaireSubTypeValidator;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.support.NoOpCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import org.springframework.data.redis.serializer.StringRedisSerializer;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

/**
 * Spring Cache + Redis 集成配置。
 *
 * <p>启用后可在 Service 方法上使用：
 * <pre>{@code
 * @Cacheable(value = CacheConfig.PROVIDER_CACHE, key = "#id")
 * public ProviderResp getById(Long id) { ... }
 *
 * @CacheEvict(value = CacheConfig.PROVIDER_CACHE, key = "#id")
 * public void update(Long id, ...) { ... }
 * }</pre>
 *
 * <p>Redis key 格式：{@code hify:{cacheName}:{key}}，例如 {@code hify:provider-cache:42}
 *
 * <p>TTL 策略（CLAUDE.md 5.2 缓存策略）：
 * <ul>
 *   <li>{@link #PROVIDER_CACHE} → 30 分钟（LLM 供应商配置）</li>
 *   <li>{@link #AGENT_CACHE} → 30 分钟（Agent 配置）</li>
 *   <li>{@link #SESSION_CACHE} → 2 小时（会话上下文）</li>
 *   <li>其他未声明的 cacheName → 走默认 30 分钟</li>
 * </ul>
 *
 * <p>注意：本类的 ObjectMapper 与 {@link RedisConfig} 中的是两份独立实例，
 * 因为 RedisCacheManager 使用自己的序列化通道，与 RedisTemplate 不共享。
 * 配置内容相同（含 default typing），但职责分离便于未来差异化调整。
 */
@Configuration
@EnableCaching
public class CacheConfig {

    public static final String PROVIDER_CACHE = "provider-cache";
    public static final String AGENT_CACHE = "agent-cache";
    public static final String SESSION_CACHE = "session-cache";

    /** 全局 key 前缀，用于隔离同 Redis 实例下其他系统的 key */
    private static final String KEY_PREFIX = "hify:";

    /** 默认 TTL：30 分钟 */
    private static final Duration DEFAULT_TTL = Duration.ofMinutes(30);

    /**
     * 生产/默认环境：Redis 缓存，TTL 见 {@link #PROVIDER_CACHE} 等常量。
     *
     * <p>{@code @Profile("!dev")} 与下面的 dev 专用 Bean 互斥——
     * 启动参数加 {@code -Dspring.profiles.active=dev} 即切换到 {@link NoOpCacheManager}，
     * 所有 {@code @Cacheable} 退化为直接调用方法，{@code @CacheEvict} 仍可执行但无副作用，
     * 开发期手工造数据 / 排查时无需再 {@code FLUSHDB}。
     */
    @Bean
    @Profile("!dev")
    public RedisCacheManager cacheManager(RedisConnectionFactory connectionFactory) {
        Map<String, RedisCacheConfiguration> caches = new HashMap<>();
        caches.put(PROVIDER_CACHE, buildConfig(Duration.ofMinutes(30)));
        caches.put(AGENT_CACHE, buildConfig(Duration.ofMinutes(30)));
        caches.put(SESSION_CACHE, buildConfig(Duration.ofHours(2)));

        return RedisCacheManager.builder(connectionFactory)
                .cacheDefaults(buildConfig(DEFAULT_TTL))
                .withInitialCacheConfigurations(caches)
                .build();
    }

    /** 开发环境：完全禁用缓存，每次都查库（避免开发期被陈旧缓存误导） */
    @Bean
    @Profile("dev")
    public CacheManager devCacheManager() {
        return new NoOpCacheManager();
    }

    /**
     * 构造单个缓存的 Redis 配置：自定义 TTL、key 前缀、序列化方式。
     *
     * @param ttl 该缓存的过期时间
     * @return Redis 缓存配置
     */
    private RedisCacheConfiguration buildConfig(Duration ttl) {
        return RedisCacheConfiguration.defaultCacheConfig()
                .entryTtl(ttl)
                .computePrefixWith(cacheName -> KEY_PREFIX + cacheName + ":")
                .serializeKeysWith(RedisSerializationContext.SerializationPair
                        .fromSerializer(new StringRedisSerializer()))
                .serializeValuesWith(RedisSerializationContext.SerializationPair
                        .fromSerializer(buildJsonSerializer()));
    }

    /**
     * 构造缓存值的 JSON 序列化器：
     * <ul>
     *   <li>支持 LocalDateTime 等 JSR310 类型</li>
     *   <li>开启 default typing，写入 {@code @class} 字段保留对象类型，反序列化时还原</li>
     * </ul>
     */
    private GenericJackson2JsonRedisSerializer buildJsonSerializer() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.setVisibility(PropertyAccessor.ALL, JsonAutoDetect.Visibility.ANY);
        mapper.registerModule(new JavaTimeModule());
        mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        mapper.activateDefaultTyping(
                LaissezFaireSubTypeValidator.instance,
                ObjectMapper.DefaultTyping.NON_FINAL,
                JsonTypeInfo.As.PROPERTY);
        return new GenericJackson2JsonRedisSerializer(mapper);
    }
}
