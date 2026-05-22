package com.hify.common.config;

import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.deser.LocalDateDeserializer;
import com.fasterxml.jackson.datatype.jsr310.deser.LocalDateTimeDeserializer;
import com.fasterxml.jackson.datatype.jsr310.ser.LocalDateSerializer;
import com.fasterxml.jackson.datatype.jsr310.ser.LocalDateTimeSerializer;
import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Spring MVC HTTP 响应体的 Jackson 全局序列化配置。
 *
 * <p>覆盖 Spring Boot 默认行为：
 * <ul>
 *   <li>{@link LocalDateTime} → {@code "yyyy-MM-dd'T'HH:mm:ss"}（秒级精度，去掉默认的纳秒）</li>
 *   <li>{@link LocalDate} → {@code "yyyy-MM-dd"}（与默认一致，显式声明便于排查）</li>
 *   <li>{@link SerializationFeature#WRITE_DATES_AS_TIMESTAMPS} 关闭（输出字符串而非毫秒数）</li>
 * </ul>
 *
 * <p>实现方式：使用 {@link Jackson2ObjectMapperBuilderCustomizer} 在 Spring Boot
 * 自动配置的 ObjectMapper 上叠加自定义序列化器，不替换整个 ObjectMapper，
 * 因此 Spring Boot 其他默认行为（如 {@code MapperFeature.DEFAULT_VIEW_INCLUSION = false}）保留。
 *
 * <p>注意：本配置仅影响 HTTP 层（Spring MVC 的 MappingJackson2HttpMessageConverter）；
 * Redis 序列化在 {@link RedisConfig} 中维护独立 ObjectMapper，两者互不干扰。
 */
@Configuration
public class JacksonConfig {

    /** ISO-8601 秒级精度，无纳秒 */
    public static final DateTimeFormatter DATETIME_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    /** ISO-8601 日期 */
    public static final DateTimeFormatter DATE_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd");

    @Bean
    public Jackson2ObjectMapperBuilderCustomizer jacksonCustomizer() {
        return builder -> builder
                .serializerByType(LocalDateTime.class, new LocalDateTimeSerializer(DATETIME_FORMATTER))
                .deserializerByType(LocalDateTime.class, new LocalDateTimeDeserializer(DATETIME_FORMATTER))
                .serializerByType(LocalDate.class, new LocalDateSerializer(DATE_FORMATTER))
                .deserializerByType(LocalDate.class, new LocalDateDeserializer(DATE_FORMATTER))
                .featuresToDisable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    }
}
