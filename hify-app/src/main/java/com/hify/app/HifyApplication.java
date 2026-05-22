package com.hify.app;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Hify 启动入口。
 *
 * <p>组件扫描范围扩大到 {@code com.hify}，覆盖所有业务模块的：
 * <ul>
 *   <li>{@code com.hify.common.exception.GlobalExceptionHandler}（全局异常处理）</li>
 *   <li>{@code com.hify.common.config.*}（MybatisPlus、Redis 等全局配置）</li>
 *   <li>{@code com.hify.{module}.config.*ModuleConfig}（各模块自有配置）</li>
 *   <li>{@code com.hify.{module}.controller.*}（各模块 REST 接口）</li>
 *   <li>{@code com.hify.{module}.service.impl.*}（业务实现）</li>
 * </ul>
 *
 * <p>{@link MapperScan} 显式列出每个模块的 mapper 包，避免误扫非 Mapper 接口。
 */
@SpringBootApplication(scanBasePackages = "com.hify")
@MapperScan({
        "com.hify.provider.mapper",
        "com.hify.agent.mapper",
        "com.hify.chat.mapper",
        "com.hify.knowledge.mapper",
        "com.hify.workflow.mapper",
        "com.hify.mcp.mapper"
})
public class HifyApplication {

    public static void main(String[] args) {
        SpringApplication.run(HifyApplication.class, args);
    }
}
