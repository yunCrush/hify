package com.hify.common.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.ThreadPoolExecutor;

/**
 * 异步执行与定时调度统一开关。
 *
 * <p>包含两件事：
 * <ul>
 *   <li>{@link EnableAsync}：开启 {@code @Async} 支持，允许在 Service 上声明异步方法。</li>
 *   <li>{@link EnableScheduling}：开启 {@code @Scheduled} 定时任务（如健康检查、配置缓存预热）。</li>
 * </ul>
 *
 * <p>{@link #asyncExecutor()} 是全局通用的异步线程池，遵循 CLAUDE.md 3.3：
 * 通过 {@link ThreadPoolTaskExecutor}（内部为 {@link ThreadPoolExecutor}）手动指定核心参数，
 * 不使用 {@code Executors.newXxx} 的内置工厂方法。
 *
 * <p>使用方式：
 * <pre>{@code
 * @Resource(name = "asyncExecutor")
 * private ThreadPoolTaskExecutor asyncExecutor;
 *
 * asyncExecutor.execute(() -> doWork());
 * // 或 @Async("asyncExecutor") 标注 Service 方法
 * }</pre>
 *
 * <p>参数选型（按 20-50 人内部使用规模）：
 * <ul>
 *   <li>{@code corePoolSize=4}：常驻 4 线程，覆盖健康检查 / 缓存预热等周期任务</li>
 *   <li>{@code maxPoolSize=16}：突发可扩容至 16，配合 100 容量队列保证排队</li>
 *   <li>{@code queueCapacity=100}：超过队列后触发 {@code CallerRunsPolicy} 降级</li>
 *   <li>{@code keepAlive=60s}：非核心线程空闲 60s 后回收</li>
 * </ul>
 */
@Slf4j
@Configuration
@EnableAsync
@EnableScheduling
public class AsyncConfig {

    @Bean(name = "asyncExecutor")
    public ThreadPoolTaskExecutor asyncExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(4);
        executor.setMaxPoolSize(16);
        executor.setQueueCapacity(100);
        executor.setKeepAliveSeconds(60);
        executor.setThreadNamePrefix("hify-async-");
        // 队列满时让提交线程自己跑，避免任务静默丢失
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        // 优雅停机：JVM 退出时等待当前任务完成，最长 30s
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();
        log.info("[AsyncConfig] asyncExecutor 初始化完成: core=4, max=16, queue=100");
        return executor;
    }
}
