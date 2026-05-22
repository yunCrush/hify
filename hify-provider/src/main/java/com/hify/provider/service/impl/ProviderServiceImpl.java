package com.hify.provider.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.hify.common.config.CacheConfig;
import com.hify.common.exception.BizException;
import com.hify.common.exception.ErrorCode;
import com.hify.common.result.PageResult;
import com.hify.common.util.PageHelper;
import com.hify.provider.dto.req.ProviderCreateReq;
import com.hify.provider.dto.req.ProviderUpdateReq;
import com.hify.provider.dto.resp.ModelConfigResp;
import com.hify.provider.dto.resp.ProviderDetailResp;
import com.hify.provider.dto.resp.ProviderHealthResp;
import com.hify.provider.dto.resp.ProviderResp;
import com.hify.provider.entity.ModelConfig;
import com.hify.provider.entity.Provider;
import com.hify.provider.entity.ProviderHealth;
import com.hify.provider.mapper.ModelConfigMapper;
import com.hify.provider.mapper.ProviderHealthMapper;
import com.hify.provider.mapper.ProviderMapper;
import com.hify.provider.service.ProviderService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * {@link ProviderService} 实现。
 *
 * <p>缓存策略（CLAUDE.md 5.2，TTL 30 分钟由 {@link CacheConfig#PROVIDER_CACHE} 统一管理）：
 * <ul>
 *   <li>{@link #getDetail(Long)} / {@link #list} 命中缓存</li>
 *   <li>{@link #create} / {@link #update(Long, ProviderUpdateReq)} / {@link #delete(Long)}
 *       用 {@code allEntries=true} 清空整个 provider-cache。理由：列表缓存的 key 含分页与过滤参数，
 *       逐条 evict 维护成本高，一刀切对 20-50 人规模无性能压力。</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class ProviderServiceImpl implements ProviderService {

    private final ProviderMapper providerMapper;
    private final ModelConfigMapper modelConfigMapper;
    private final ProviderHealthMapper providerHealthMapper;

    // ── 写操作 ────────────────────────────────────────────────

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(cacheNames = CacheConfig.PROVIDER_CACHE, allEntries = true)
    public ProviderResp create(ProviderCreateReq req) {
        assertNameNotExists(req.getName(), null);

        Provider entity = new Provider();
        BeanUtils.copyProperties(req, entity);
        // 兜底默认值（DTO 允许为 null）
        if (entity.getEnabled() == null) {
            entity.setEnabled(1);
        }
        if (entity.getSortOrder() == null) {
            entity.setSortOrder(0);
        }
        providerMapper.insert(entity);
        return toResp(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(cacheNames = CacheConfig.PROVIDER_CACHE, allEntries = true)
    public ProviderResp update(Long id, ProviderUpdateReq req) {
        Provider existing = providerMapper.selectById(id);
        if (existing == null) {
            throw new BizException(ErrorCode.PROVIDER_NOT_FOUND, "Provider 不存在: id=" + id);
        }
        assertNameNotExists(req.getName(), id);

        BeanUtils.copyProperties(req, existing);
        providerMapper.updateById(existing);
        return toResp(existing);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(cacheNames = CacheConfig.PROVIDER_CACHE, allEntries = true)
    public void delete(Long id) {
        Provider existing = providerMapper.selectById(id);
        if (existing == null) {
            throw new BizException(ErrorCode.PROVIDER_NOT_FOUND, "Provider 不存在: id=" + id);
        }
        providerMapper.deleteById(id);

        // 关联软删 provider_health（1:1），避免重建时残留旧记录
        LambdaQueryWrapper<ProviderHealth> healthWrapper = new LambdaQueryWrapper<ProviderHealth>()
                .eq(ProviderHealth::getProviderId, id);
        providerHealthMapper.delete(healthWrapper);
    }

    // ── 读操作 ────────────────────────────────────────────────

    @Override
    @Cacheable(cacheNames = CacheConfig.PROVIDER_CACHE, key = "'detail:' + #p0")
    public ProviderDetailResp getDetail(Long id) {
        Provider provider = providerMapper.selectById(id);
        if (provider == null) {
            throw new BizException(ErrorCode.PROVIDER_NOT_FOUND, "Provider 不存在: id=" + id);
        }

        List<ModelConfig> models = modelConfigMapper.selectList(
                new LambdaQueryWrapper<ModelConfig>()
                        .eq(ModelConfig::getProviderId, id)
                        .orderByAsc(ModelConfig::getSortOrder)
                        .orderByDesc(ModelConfig::getId)
        );

        ProviderHealth health = providerHealthMapper.selectOne(
                new LambdaQueryWrapper<ProviderHealth>()
                        .eq(ProviderHealth::getProviderId, id)
                        .last("LIMIT 1")
        );

        ProviderDetailResp resp = new ProviderDetailResp();
        BeanUtils.copyProperties(provider, resp);
        resp.setAuthConfig(provider.getAuthConfig());
        resp.setExtraConfig(provider.getExtraConfig());
        resp.setModels(models.stream().map(this::toModelResp).toList());
        resp.setHealth(health == null ? null : toHealthResp(health));

        // 列表共用的汇总字段（详情走单条聚合，无需再批量查询）
        resp.setModelCount((int) models.stream()
                .filter(m -> Integer.valueOf(1).equals(m.getEnabled()))
                .count());
        resp.setHealthStatus(health == null ? "UNKNOWN" : health.getStatus());
        resp.setHealthLatencyMs(health == null || health.getLatencyMs() == null ? 0 : health.getLatencyMs());
        return resp;
    }

    @Override
    @Cacheable(
            cacheNames = CacheConfig.PROVIDER_CACHE,
            key = "'list:' + #p0 + ':' + #p1 + ':' + #p2 + ':' + #p3"
    )
    public PageResult<ProviderResp> list(String providerType, Integer enabled, Integer page, Integer pageSize) {
        Page<Provider> p = PageHelper.toPage(page, pageSize);
        LambdaQueryWrapper<Provider> wrapper = new LambdaQueryWrapper<Provider>()
                // CLAUDE.md 7.1：禁止硬编码字段名字符串，统一走 Lambda
                .eq(providerType != null && !providerType.isBlank(), Provider::getProviderType, providerType)
                .eq(enabled != null, Provider::getEnabled, enabled)
                .orderByAsc(Provider::getSortOrder)
                .orderByAsc(Provider::getId);
        p = providerMapper.selectPage(p, wrapper);

        // 批量填充 modelCount / healthStatus / healthLatencyMs，避免 N+1
        List<Long> ids = p.getRecords().stream().map(Provider::getId).toList();
        Map<Long, Integer> modelCountByProvider = batchLoadEnabledModelCount(ids);
        Map<Long, ProviderHealth> healthByProvider = batchLoadHealth(ids);

        return PageHelper.toPageResult(p, provider -> {
            ProviderResp resp = toResp(provider);
            resp.setModelCount(modelCountByProvider.getOrDefault(provider.getId(), 0));
            ProviderHealth h = healthByProvider.get(provider.getId());
            resp.setHealthStatus(h == null ? "UNKNOWN" : h.getStatus());
            resp.setHealthLatencyMs(h == null || h.getLatencyMs() == null ? 0 : h.getLatencyMs());
            return resp;
        });
    }

    /** 一次性把当前页所有 provider 的"启用模型数"查回来，Java 侧分组计数 */
    private Map<Long, Integer> batchLoadEnabledModelCount(List<Long> providerIds) {
        if (providerIds.isEmpty()) {
            return Map.of();
        }
        List<ModelConfig> models = modelConfigMapper.selectList(
                new LambdaQueryWrapper<ModelConfig>()
                        .in(ModelConfig::getProviderId, providerIds)
                        .eq(ModelConfig::getEnabled, 1)
        );
        return models.stream().collect(Collectors.groupingBy(
                ModelConfig::getProviderId,
                Collectors.collectingAndThen(Collectors.counting(), Long::intValue)
        ));
    }

    /** 一次性查回当前页所有 provider 的健康行；缺失项调用方按 UNKNOWN 兜底 */
    private Map<Long, ProviderHealth> batchLoadHealth(List<Long> providerIds) {
        if (providerIds.isEmpty()) {
            return Map.of();
        }
        List<ProviderHealth> healths = providerHealthMapper.selectList(
                new LambdaQueryWrapper<ProviderHealth>()
                        .in(ProviderHealth::getProviderId, providerIds)
        );
        return healths.stream().collect(Collectors.toMap(
                ProviderHealth::getProviderId, h -> h, (a, b) -> a
        ));
    }

    // ── 私有工具 ──────────────────────────────────────────────

    /**
     * 校验名称在未删除范围内唯一（更新时可排除自身）。
     *
     * @param name      待校验名称
     * @param excludeId 更新场景的自身 id；新建时传 null
     */
    private void assertNameNotExists(String name, Long excludeId) {
        LambdaQueryWrapper<Provider> wrapper = new LambdaQueryWrapper<Provider>()
                .eq(Provider::getName, name)
                .ne(excludeId != null, Provider::getId, excludeId)
                .last("LIMIT 1");
        Provider conflict = providerMapper.selectOne(wrapper);
        if (conflict != null) {
            throw new BizException(ErrorCode.PROVIDER_NAME_DUPLICATE,
                    "Provider 名称已存在: name=" + name);
        }
    }

    /** Provider → ProviderResp 基础视图转换 */
    private ProviderResp toResp(Provider entity) {
        ProviderResp resp = new ProviderResp();
        BeanUtils.copyProperties(entity, resp);
        return resp;
    }

    /** ModelConfig → ModelConfigResp 转换 */
    private ModelConfigResp toModelResp(ModelConfig entity) {
        ModelConfigResp resp = new ModelConfigResp();
        BeanUtils.copyProperties(entity, resp);
        return resp;
    }

    /** ProviderHealth → ProviderHealthResp 转换 */
    private ProviderHealthResp toHealthResp(ProviderHealth entity) {
        ProviderHealthResp resp = new ProviderHealthResp();
        BeanUtils.copyProperties(entity, resp);
        return resp;
    }
}
