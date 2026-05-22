package com.hify.provider.dto.resp;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * ProviderHealth 响应 DTO。
 *
 * <p>嵌入在 {@link ProviderDetailResp} 中。
 * 当 provider 尚未做过健康检测时，详情接口的 {@code health} 字段可能为 null。
 */
@Data
public class ProviderHealthResp implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 状态：UNKNOWN / UP / DOWN */
    private String status;

    /** 上次检测时间（成功/失败均更新） */
    private LocalDateTime lastCheckAt;

    /** 上次成功探测时间；从未成功过为 null */
    private LocalDateTime lastSuccessAt;

    /** 上次连通测试延迟（毫秒） */
    private Integer latencyMs;

    /** 失败分类：auth / network / timeout / quota */
    private String lastErrorCode;

    /** 失败原因摘要 */
    private String lastErrorMessage;

    /** 连续失败次数 */
    private Integer failCount;
}
