package com.hify.provider.dto.req;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.Map;

/**
 * 创建 Provider 的请求参数。
 *
 * <p>校验责任分层：
 * <ul>
 *   <li>本 DTO 仅做字段级 JSR303 校验（非空、长度）</li>
 *   <li>名称唯一性、{@code authConfig} 结构与 {@code authType} 的匹配性由 Service 校验</li>
 * </ul>
 */
@Data
public class ProviderCreateReq {

    /** 业务编码（slug），全局唯一 */
    @NotBlank(message = "code 不能为空")
    @Size(max = 64, message = "code 长度不能超过 64")
    private String code;

    /** 展示名称 */
    @NotBlank(message = "name 不能为空")
    @Size(max = 128, message = "name 长度不能超过 128")
    private String name;

    /** 协议族：openai_compatible / anthropic / gemini / ollama */
    @NotBlank(message = "providerType 不能为空")
    @Size(max = 32, message = "providerType 长度不能超过 32")
    private String providerType;

    /** API Base URL */
    @NotBlank(message = "baseUrl 不能为空")
    @Size(max = 512, message = "baseUrl 长度不能超过 512")
    private String baseUrl;

    /** 鉴权方式：BEARER_TOKEN / API_KEY_HEADER / QUERY_PARAM / CUSTOM_HEADERS / NONE */
    @NotBlank(message = "authType 不能为空")
    @Size(max = 32, message = "authType 长度不能超过 32")
    private String authType;

    /** 鉴权配置（结构由 authType 决定，由 Service 进一步校验） */
    @NotNull(message = "authConfig 不能为空")
    private Map<String, Object> authConfig;

    /** 协议特有配置（可选，缺省视为空对象） */
    private Map<String, Object> extraConfig;

    /** 是否启用：0 否 1 是，缺省 1 */
    private Integer enabled;

    /** 排序值，缺省 0 */
    private Integer sortOrder;

    /** 备注 */
    @Size(max = 512, message = "remark 长度不能超过 512")
    private String remark;
}
