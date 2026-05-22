package com.hify.common.config;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.annotation.PropertyAccessor;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.jsontype.impl.LaissezFaireSubTypeValidator;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.StringRedisSerializer;

/**
 * Redis 全局配置。
 *
 * <p>序列化策略：
 * <ul>
 *   <li>Key（含 Hash Key）使用 {@link StringRedisSerializer}，保证 redis-cli 可读</li>
 *   <li>Value（含 Hash Value）使用 JSON 序列化，并写入类型信息以支持反序列化回原始类型</li>
 * </ul>
 *
 * <p>注：默认开启 {@code activateDefaultTyping}，反序列化时会按 JSON 中的 {@code @class}
 * 字段还原对象。仅用于内部缓存（数据均由本服务写入），不接受外部不可信输入。
 */
@Configuration
public class RedisConfig {

    /**
     * 自定义 RedisTemplate&lt;String, Object&gt;，覆盖 Spring Boot 默认的 JDK 序列化模板。
     */
    @Bean
    public RedisTemplate<String, Object> redisTemplate(RedisConnectionFactory connectionFactory) {
        RedisTemplate<String, Object> template = new RedisTemplate<>();
        template.setConnectionFactory(connectionFactory);

        StringRedisSerializer keySerializer = new StringRedisSerializer();
        template.setKeySerializer(keySerializer);
        template.setHashKeySerializer(keySerializer);

        GenericJackson2JsonRedisSerializer valueSerializer =
                new GenericJackson2JsonRedisSerializer(buildObjectMapper());
        template.setValueSerializer(valueSerializer);
        template.setHashValueSerializer(valueSerializer);

        template.afterPropertiesSet();
        return template;
    }

    /**
     * 构建 Redis 序列化使用的 ObjectMapper：
     * <ul>
     *   <li>注册 JSR310 模块，支持 LocalDateTime 等</li>
     *   <li>禁用时间戳格式，使用 ISO-8601 字符串便于排查</li>
     *   <li>开启 default typing，写入 {@code @class} 字段保留对象类型</li>
     * </ul>
     */
    private ObjectMapper buildObjectMapper() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.setVisibility(PropertyAccessor.ALL, JsonAutoDetect.Visibility.ANY);
        mapper.registerModule(new JavaTimeModule());
        mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        mapper.activateDefaultTyping(
                LaissezFaireSubTypeValidator.instance,
                ObjectMapper.DefaultTyping.NON_FINAL,
                JsonTypeInfo.As.PROPERTY);
        return mapper;
    }
}
