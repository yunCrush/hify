package com.hify.provider.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 供应商健康状态。
 *
 * <p>与 {@link Provider} 1:1，独立成表，避免与 provider 配置缓存竞争（CLAUDE.md 5.2：
 * 配置 30 分钟缓存，而健康状态高频写、易过期，二者拆开更稳）。
 *
 * <p>不继承 {@code BaseEntity}：本表字段语义更接近"观测快照"而非业务实体，
 * 与对话/Agent 等业务表的生命周期管理方式不同，因此显式声明所有字段，
 * 但仍保留 {@code id / createdAt / updatedAt / deleted} 列以符合 DDL 通用约定。
 *
 * <p>写入来源：
 * <ul>
 *   <li>主动探测：{@code POST /api/v1/providers/{id}/test-connection} 同步写</li>
 *   <li>被动观测：Resilience4j 事件监听器在调用失败时异步更新 {@link #consecutiveFailures}</li>
 * </ul>
 */
@Getter
@Setter
@TableName("provider_health")
public class ProviderHealth implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** provider.id（与 provider 1:1） */
    private Long providerId;

    /** 状态：{@code UNKNOWN / UP / DOWN} */
    private String status;

    /** 上次检测时间（成功/失败均更新） */
    private LocalDateTime lastCheckAt;

    /** 上次成功探测时间；从未成功过为 {@code null} */
    private LocalDateTime lastSuccessAt;

    /** 上次连通测试延迟（毫秒） */
    private Integer latencyMs;

    /** 失败分类：{@code auth / network / timeout / quota} */
    private String lastErrorCode;

    /** 失败原因摘要 */
    private String lastErrorMessage;

    /** 连续失败次数（达 3 标记 DOWN，成功时归零） */
    private Integer failCount;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;

    /** 逻辑删除：0 未删 1 已删 */
    @TableLogic
    private Integer deleted;
}
