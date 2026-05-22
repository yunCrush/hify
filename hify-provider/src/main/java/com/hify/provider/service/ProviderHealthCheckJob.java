package com.hify.provider.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.hify.common.exception.LlmApiException;
import com.hify.provider.dto.resp.ConnectionTestResult;
import com.hify.provider.entity.Provider;
import com.hify.provider.entity.ProviderHealth;
import com.hify.provider.mapper.ProviderHealthMapper;
import com.hify.provider.mapper.ProviderMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Component;

import jakarta.annotation.Resource;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 供应商健康检查定时任务。
 *
 * <p>每分钟扫描一次所有 {@code enabled=1} 的 provider，并行触发连通性测试：
 * <ul>
 *   <li>主线程仅做"取列表 + 分发"，单次扫描耗时不超过几毫秒</li>
 *   <li>每个 provider 的实际 HTTP 探测下放到 {@code asyncExecutor}（线程池在 {@code hify-common} 的 {@code AsyncConfig}），
 *       并发度由线程池决定，慢供应商不会拖累快供应商</li>
 * </ul>
 *
 * <p>状态机：
 * <ul>
 *   <li>成功 → {@code status=UP}、{@code latency_ms}、{@code last_success_at} 更新、{@code fail_count} 归零</li>
 *   <li>失败 → {@code fail_count += 1}；累计 ≥3 才标记 {@code status=DOWN}（中间态保持原 status）</li>
 *   <li>从未探测过的 provider 首次成功直接 {@code UNKNOWN → UP}；首次失败保持 {@code UNKNOWN} 直至阈值</li>
 * </ul>
 *
 * <p>放在 {@code service} 包而非新建 {@code scheduler} 包，遵循 CLAUDE.md 7.1 既有包结构约定。
 */
@Slf4j
@Component
public class ProviderHealthCheckJob {

    /** 标记 DOWN 所需的连续失败次数 */
    private static final int FAIL_THRESHOLD = 3;

    private static final String STATUS_UP = "UP";
    private static final String STATUS_DOWN = "DOWN";

    /** {@link LlmApiException.ErrorType} → 健康表 last_error_code 的映射 */
    private static final String ERROR_CODE_AUTH = "auth";
    private static final String ERROR_CODE_NETWORK = "network";
    private static final String ERROR_CODE_TIMEOUT = "timeout";
    private static final String ERROR_CODE_QUOTA = "quota";

    private final ProviderMapper providerMapper;
    private final ProviderHealthMapper providerHealthMapper;
    private final ProviderConnectivityService connectivityService;

    @Resource(name = "asyncExecutor")
    private ThreadPoolTaskExecutor asyncExecutor;

    public ProviderHealthCheckJob(ProviderMapper providerMapper,
                                  ProviderHealthMapper providerHealthMapper,
                                  ProviderConnectivityService connectivityService) {
        this.providerMapper = providerMapper;
        this.providerHealthMapper = providerHealthMapper;
        this.connectivityService = connectivityService;
    }

    /**
     * 主调度入口：每分钟执行，仅做列表查询和任务分发，不在此线程内做 HTTP 调用。
     *
     * <p>{@code initialDelay=30s} 给应用启动留缓冲，避免与 Spring 上下文初始化、Redis/DB 连接池预热抢资源。
     * todo: 日常开发不开启
     */
    // @Scheduled(fixedRate = 60_000, initialDelay = 30_000)
    public void scanAll() {
        List<Provider> providers = providerMapper.selectList(
                new LambdaQueryWrapper<Provider>().eq(Provider::getEnabled, 1)
        );
        if (providers.isEmpty()) {
            log.debug("[健康检查] 无启用中的 provider，跳过");
            return;
        }
        log.info("[健康检查] 扫描 {} 个启用中的 provider，分发到 asyncExecutor", providers.size());
        for (Provider p : providers) {
            Long providerId = p.getId();
            asyncExecutor.execute(() -> safeCheck(providerId));
        }
    }

    /** 单个 provider 的检查包裹层，吞掉一切异常避免影响其他 provider */
    private void safeCheck(Long providerId) {
        try {
            ConnectionTestResult result = connectivityService.test(providerId);
            if (result.isSuccess()) {
                onSuccess(providerId, result);
            } else {
                onFailure(providerId, result);
            }
        } catch (Exception e) {
            // BizException(PROVIDER_NOT_FOUND) 等异常理论上不会到这（id 来自上一查询），
            // 但仍兜底以隔离单个 provider 的故障。
            log.warn("[健康检查] providerId={} 检查异常: {}", providerId, e.getMessage());
        }
    }

    private void onSuccess(Long providerId, ConnectionTestResult result) {
        LocalDateTime now = LocalDateTime.now();
        ProviderHealth health = loadOrInit(providerId);
        health.setStatus(STATUS_UP);
        health.setLatencyMs((int) result.getLatencyMs());
        health.setLastCheckAt(now);
        health.setLastSuccessAt(now);
        health.setLastErrorCode("");
        health.setLastErrorMessage("");
        health.setFailCount(0);
        persist(health);
        log.debug("[健康检查] providerId={} → UP ({}ms, {} models)",
                providerId, result.getLatencyMs(), result.getModelCount());
    }

    private void onFailure(Long providerId, ConnectionTestResult result) {
        ProviderHealth health = loadOrInit(providerId);
        int newFails = (health.getFailCount() == null ? 0 : health.getFailCount()) + 1;

        health.setLastCheckAt(LocalDateTime.now());
        health.setLatencyMs((int) result.getLatencyMs());
        health.setLastErrorMessage(truncate(result.getErrorMessage(), 512));
        health.setLastErrorCode(classifyError(result.getErrorMessage()));
        health.setFailCount(newFails);
        if (newFails >= FAIL_THRESHOLD) {
            health.setStatus(STATUS_DOWN);
        }
        // 否则保留原 status（UP 或 UNKNOWN）——CLAUDE.md 7.1 不引入"中间态"避免设计膨胀
        persist(health);
        log.info("[健康检查] providerId={} 失败 ({}/{}): {}",
                providerId, newFails, FAIL_THRESHOLD, health.getLastErrorMessage());
    }

    /** 加载现有 health 记录；不存在时构造一个待 insert 的空对象（status=UNKNOWN） */
    private ProviderHealth loadOrInit(Long providerId) {
        ProviderHealth existing = providerHealthMapper.selectOne(
                new LambdaQueryWrapper<ProviderHealth>()
                        .eq(ProviderHealth::getProviderId, providerId)
                        .last("LIMIT 1")
        );
        if (existing != null) {
            return existing;
        }
        ProviderHealth init = new ProviderHealth();
        init.setProviderId(providerId);
        init.setStatus("UNKNOWN");
        init.setFailCount(0);
        return init;
    }

    private void persist(ProviderHealth health) {
        if (health.getId() == null) {
            providerHealthMapper.insert(health);
        } else {
            providerHealthMapper.updateById(health);
        }
    }

    /**
     * 从错误消息粗分类失败类型，写入 {@code last_error_code} 便于看板聚合。
     *
     * <p>当前根据 {@link ConnectionTestResult#getErrorMessage()} 的关键字识别——
     * 未来改造为直接捕获 {@link LlmApiException.ErrorType} 后这段可以删掉。
     */
    private String classifyError(String message) {
        if (message == null) {
            return ERROR_CODE_NETWORK;
        }
        if (message.contains("认证失败") || message.contains("401")) {
            return ERROR_CODE_AUTH;
        }
        if (message.contains("超时") || message.contains("timeout")) {
            return ERROR_CODE_TIMEOUT;
        }
        if (message.contains("频率超限") || message.contains("429")) {
            return ERROR_CODE_QUOTA;
        }
        return ERROR_CODE_NETWORK;
    }

    private String truncate(String s, int max) {
        if (s == null) {
            return "";
        }
        return s.length() <= max ? s : s.substring(0, max);
    }
}
