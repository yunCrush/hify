package com.hify.provider.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.hify.common.entity.BaseEntity;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * Provider 下的模型配置。
 *
 * <p>与 {@link Provider} 1:N；同一 provider 下 {@link #code} 唯一。
 * 能力位拆为独立 TINYINT 列（与既有 {@code supports_stream / supports_tools} 风格一致），
 * 便于 SQL 直接过滤。
 */
@Getter
@Setter
@TableName("model_config")
public class ModelConfig extends BaseEntity {

    /** 所属 provider.id */
    private Long providerId;

    /** 模型代码（供应商 API 中的真实 id）：{@code gpt-4o / claude-3-5-sonnet} 等 */
    private String code;

    /** 展示名称 */
    private String name;

    /** 类型：1 对话 2 嵌入 3 重排 */
    private Integer modelType;

    /** 上下文窗口长度（token） */
    private Integer contextLength;

    /** 默认输出最大 token */
    private Integer maxTokens;

    /** 默认温度 */
    private BigDecimal temperature;

    /** 是否支持流式输出：0 否 1 是 */
    private Integer supportsStream;

    /** 是否支持函数调用：0 否 1 是 */
    private Integer supportsTools;

    /** 是否支持视觉输入：0 否 1 是 */
    private Integer supportsVision;

    /** 是否支持 JSON 模式：0 否 1 是 */
    private Integer supportsJson;

    /** 输入价（每 1K tokens，0 表示未填） */
    @TableField("input_price_per_1k")
    private BigDecimal inputPricePer1k;

    /** 输出价（每 1K tokens，0 表示未填） */
    @TableField("output_price_per_1k")
    private BigDecimal outputPricePer1k;

    /** 是否启用：0 否 1 是 */
    private Integer enabled;

    /** 排序值，升序 */
    private Integer sortOrder;
}
