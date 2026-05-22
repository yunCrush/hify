package com.hify.provider.dto.resp;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * Provider 基础响应（列表场景使用）。
 *
 * <p>不含 {@code authConfig} 与 {@code extraConfig}——出于安全性与响应体积考虑，
 * 这两个字段只在 {@link ProviderDetailResp} 详情接口暴露。
 *
 * <p>实现 {@link Serializable} 是为了支持 Spring Cache 的 Redis 序列化。
 */
@Data
public class ProviderResp implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String code;
    private String name;
    private String providerType;
    private String baseUrl;
    private String authType;
    private Integer enabled;
    private Integer sortOrder;
    private String remark;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    // ── 关联汇总字段（列表与详情共用，由 Service 层批量填充以避免 N+1）──

    /** 启用中的模型数量 */
    private Integer modelCount;

    /** 当前健康状态：UNKNOWN / UP / DOWN；未关联 provider_health 时为 UNKNOWN */
    private String healthStatus;

    /** 上次连通测试延迟（毫秒）；无记录时为 0 */
    private Integer healthLatencyMs;
}
