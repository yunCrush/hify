package com.hify.common.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 所有业务 Entity 的基类，统一承载 CLAUDE.md 4.1 定义的四个通用字段。
 *
 * <ul>
 *   <li>{@code id}：主键，BIGINT 自增</li>
 *   <li>{@code createdAt}：创建时间，由 {@code MybatisPlusConfig.HifyMetaObjectHandler}
 *       在 INSERT 时自动填充</li>
 *   <li>{@code updatedAt}：更新时间，INSERT 与 UPDATE 时自动填充</li>
 *   <li>{@code deleted}：逻辑删除标志，0=未删 1=已删。所有查询会自动追加
 *       {@code WHERE deleted = 0}，故复合索引必须包含 deleted 列（CLAUDE.md 4.2）</li>
 * </ul>
 *
 * <p>使用示例：
 * <pre>{@code
 * @Getter @Setter
 * @TableName("provider")
 * public class Provider extends BaseEntity {
 *     private String code;
 *     private String name;
 *     // ...
 * }
 * }</pre>
 *
 * <p>注意：
 * <ul>
 *   <li>子类字段使用 {@code @Getter @Setter} 即可，{@code id} / 时间字段 / {@code deleted}
 *       的 getter/setter 由本类提供</li>
 *   <li>子类不要重复声明 {@code @TableLogic} 或时间字段，避免与基类冲突</li>
 *   <li>表必须严格遵守 DDL 约定：列名 {@code id / created_at / updated_at / deleted}，
 *       否则 MyBatis-Plus 自动驼峰转下划线无法对应</li>
 * </ul>
 */
@Getter
@Setter
public abstract class BaseEntity implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键，DB 自增。INSERT 时为 null，由数据库分配。 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 创建时间，仅 INSERT 时填充，后续 UPDATE 不修改。 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    /** 更新时间，INSERT 与每次 UPDATE 都会刷新。 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;

    /** 逻辑删除标志：0=未删 1=已删。MyBatis-Plus 全局配置自动处理。 */
    @TableLogic
    private Integer deleted;
}
