package com.hify.provider.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hify.provider.entity.DemoItem;

/**
 * DemoItem Mapper。
 *
 * <p>继承 {@link BaseMapper} 即获得标准 CRUD（insert/updateById/selectById/deleteById/selectPage 等）。
 * 由 {@code HifyApplication} 的 {@code @MapperScan} 自动注册，无需 {@code @Mapper} 注解。
 */
public interface DemoItemMapper extends BaseMapper<DemoItem> {
}
