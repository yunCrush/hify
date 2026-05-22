package com.hify.knowledge.config;

import org.springframework.context.annotation.Configuration;

/**
 * Knowledge 模块配置类，预留给模块内 @Bean 定义。
 *
 * <p>典型用途：pgvector JdbcTemplate（独立数据源）、文档分块策略、Embedding 模型客户端。
 */
@Configuration
public class KnowledgeModuleConfig {
}
