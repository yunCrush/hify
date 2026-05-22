package com.hify.provider.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.hify.common.entity.BaseEntity;
import lombok.Getter;
import lombok.Setter;

/**
 * 架构验证用演示实体（业务功能稳定后可删除）。
 *
 * <p>演示如何继承 {@link BaseEntity} 复用 id / createdAt / updatedAt / deleted 通用字段，
 * 子类只声明业务字段。
 */
@Getter
@Setter
@TableName("demo_item")
public class DemoItem extends BaseEntity {

    /** 名称 */
    private String name;

    /** 状态：0待处理 1处理中 2完成 */
    private Integer status;
}
