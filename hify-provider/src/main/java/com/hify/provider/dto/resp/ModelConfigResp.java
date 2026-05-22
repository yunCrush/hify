package com.hify.provider.dto.resp;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * ModelConfig 响应 DTO。
 *
 * <p>用于 Provider 详情接口中嵌入模型清单。
 */
@Data
public class ModelConfigResp implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private Long providerId;
    private String code;
    private String name;
    private Integer modelType;
    private Integer contextLength;
    private Integer maxTokens;
    private BigDecimal temperature;
    private Integer supportsStream;
    private Integer supportsTools;
    private Integer supportsVision;
    private Integer supportsJson;
    private BigDecimal inputPricePer1k;
    private BigDecimal outputPricePer1k;
    private Integer enabled;
    private Integer sortOrder;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
