package com.hify.provider.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.hify.common.entity.BaseEntity;
import lombok.Getter;
import lombok.Setter;

import java.util.Map;

/**
 * LLM 供应商实例。
 *
 * <p>一个 Provider 表示一份对外可调用的供应商接入配置，绑定一个协议族（{@link #providerType}）
 * 和一种鉴权方式（{@link #authType}）。同一协议族可以创建多个实例（如 OpenAI 官方 +
 * DeepSeek + 内网 OneAPI 都属于 openai_compatible）。
 *
 * <p>设计要点（参见 CLAUDE.md、schema.sql）：
 * <ul>
 *   <li>{@code providerType} 与 {@code authType} 拆为两个正交字段，避免枚举爆炸</li>
 *   <li>{@link #authConfig} 在 Service 层 AES-256-GCM 加密后再写库；返回前端时尾 4 位脱敏</li>
 *   <li>{@link #extraConfig} 兜底协议特有字段（如 Anthropic 的 {@code anthropic-version}）</li>
 *   <li>{@code @TableName(autoResultMap = true)} 必须开启，否则 JSON TypeHandler 在 SELECT 时不生效</li>
 * </ul>
 */
@Getter
@Setter
@TableName(value = "provider", autoResultMap = true)
public class Provider extends BaseEntity {

    /** 业务编码（slug），全局唯一，如 {@code openai-prod} / {@code deepseek-prod} */
    private String code;

    /** 展示名称（用户别名，如"公司 OpenAI 账号"） */
    private String name;

    /** 协议族：{@code openai_compatible / anthropic / gemini / ollama} */
    private String providerType;

    /** API Base URL */
    private String baseUrl;

    /** 鉴权方式：{@code BEARER_TOKEN / API_KEY_HEADER / QUERY_PARAM / CUSTOM_HEADERS / NONE} */
    private String authType;

    /**
     * 鉴权配置 JSON。结构随 {@link #authType} 变化：
     * <ul>
     *   <li>BEARER_TOKEN: {@code {"apiKey": "***"}}</li>
     *   <li>API_KEY_HEADER: {@code {"apiKey": "***", "headerName": "x-api-key"}}</li>
     *   <li>QUERY_PARAM: {@code {"apiKey": "***", "paramName": "key"}}</li>
     *   <li>CUSTOM_HEADERS: {@code {"headers": {...}}}</li>
     *   <li>NONE: {@code {}}</li>
     * </ul>
     *
     * <p><strong>安全：</strong>Service 层负责加解密，Mapper 看到的是密文字符串。
     */
    @TableField(typeHandler = JacksonTypeHandler.class)
    private Map<String, Object> authConfig;

    /**
     * 协议特有配置 JSON。用于承载 Adapter 需要的非鉴权扩展字段，例如：
     * <ul>
     *   <li>Anthropic: {@code {"anthropic-version": "2023-06-01"}}</li>
     *   <li>Azure OpenAI: {@code {"api-version": "2024-08-01-preview", "deployment": "..."}}</li>
     * </ul>
     */
    @TableField(typeHandler = JacksonTypeHandler.class)
    private Map<String, Object> extraConfig;

    /** 是否启用：0 否 1 是 */
    private Integer enabled;

    /** 排序值，升序 */
    private Integer sortOrder;

    /** 备注 */
    private String remark;
}
