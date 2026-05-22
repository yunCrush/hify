package com.hify.common.config;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.BlockAttackInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import lombok.extern.slf4j.Slf4j;
import org.apache.ibatis.reflection.MetaObject;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.LocalDateTime;

/**
 * MyBatis-Plus 全局配置。
 *
 * <p>配置项：
 * <ul>
 *   <li>分页插件：{@link PaginationInnerInterceptor}，主库为 MySQL，单条查询上限 500 条</li>
 *   <li>防全表更新插件：{@link BlockAttackInnerInterceptor}，禁止 update / delete 不带 where</li>
 *   <li>自动填充：{@link HifyMetaObjectHandler} 处理 createdAt / updatedAt</li>
 * </ul>
 *
 * <p>逻辑删除约定（CLAUDE.md 4.1）：
 * <ul>
 *   <li>每个 Entity 的 {@code deleted} 字段必须加 {@code @TableLogic} 注解</li>
 *   <li>已删除值 = 1，未删除值 = 0（与 MyBatis-Plus 默认一致，无需额外配置）</li>
 *   <li>所有查询会自动追加 {@code WHERE deleted = 0}，故复合索引必须包含 deleted 列</li>
 * </ul>
 *
 * <p>注：pgvector 走 PostgreSQL，不经过 MyBatis-Plus 分页拦截器，
 * 由 hify-knowledge 自行用 JdbcTemplate 处理向量检索。
 */
@Slf4j
@Configuration
public class MybatisPlusConfig {

    /**
     * 拦截器链：分页 + 防全表更新。
     */
    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();

        PaginationInnerInterceptor pagination = new PaginationInnerInterceptor(DbType.MYSQL);
        pagination.setMaxLimit(500L);                    // 单次查询上限，防止误传超大 pageSize
        pagination.setOverflow(false);                   // 超出总页数时返回空，不回到首页
        interceptor.addInnerInterceptor(pagination);

        interceptor.addInnerInterceptor(new BlockAttackInnerInterceptor());

        return interceptor;
    }

    /**
     * 自动填充处理器：插入时填充 createdAt + updatedAt，更新时仅刷新 updatedAt。
     */
    @Bean
    public MetaObjectHandler metaObjectHandler() {
        return new HifyMetaObjectHandler();
    }

    /**
     * 字段自动填充实现，字段名对应 Entity 中驼峰命名的 createdAt / updatedAt
     * （DB 列名 created_at / updated_at 由 map-underscore-to-camel-case 自动映射）。
     */
    static class HifyMetaObjectHandler implements MetaObjectHandler {

        @Override
        public void insertFill(MetaObject metaObject) {
            LocalDateTime now = LocalDateTime.now();
            this.strictInsertFill(metaObject, "createdAt", LocalDateTime.class, now);
            this.strictInsertFill(metaObject, "updatedAt", LocalDateTime.class, now);
        }

        @Override
        public void updateFill(MetaObject metaObject) {
            this.strictUpdateFill(metaObject, "updatedAt", LocalDateTime.class, LocalDateTime.now());
        }
    }
}
