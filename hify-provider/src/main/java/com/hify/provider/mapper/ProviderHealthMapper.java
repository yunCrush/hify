package com.hify.provider.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hify.provider.entity.ProviderHealth;

/**
 * ProviderHealth Mapper。
 *
 * <p>继承 {@link BaseMapper} 即获得标准 CRUD。
 * 由 {@code HifyApplication} 的 {@code @MapperScan} 自动注册，无需 {@code @Mapper} 注解。
 * 查询请使用 {@code LambdaQueryWrapper}（CLAUDE.md 7.1），禁止硬编码字段名字符串。
 */
public interface ProviderHealthMapper extends BaseMapper<ProviderHealth> {
}
