package com.hify.provider.controller;

import com.hify.common.result.PageResult;
import com.hify.common.result.Result;
import com.hify.provider.dto.req.ProviderCreateReq;
import com.hify.provider.dto.req.ProviderUpdateReq;
import com.hify.provider.dto.resp.ConnectionTestResult;
import com.hify.provider.dto.resp.ProviderDetailResp;
import com.hify.provider.dto.resp.ProviderResp;
import com.hify.provider.service.ProviderConnectivityService;
import com.hify.provider.service.ProviderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * LLM 供应商管理接口。
 *
 * <p>路径 {@code /api/v1/providers}（CLAUDE.md 6.1：资源名复数、kebab-case、统一前缀 {@code /api/v1}）。
 * 所有接口返回 {@link Result}（{@link PageResult} 本身已是其子类），入参用 {@link Valid} 触发 JSR303 校验，
 * 校验失败由 {@code GlobalExceptionHandler} 统一翻译成 {@code code=1001}。
 */
@RestController
@RequestMapping("/api/v1/providers")
@RequiredArgsConstructor
public class ProviderController {

    private final ProviderService providerService;
    private final ProviderConnectivityService providerConnectivityService;

    /** 创建供应商 */
    @PostMapping
    public Result<ProviderResp> create(@Valid @RequestBody ProviderCreateReq req) {
        return Result.ok(providerService.create(req));
    }

    /** 全量更新供应商（PUT 语义：所有字段必传） */
    @PutMapping("/{id}")
    public Result<ProviderResp> update(@PathVariable("id") Long id,
                                       @Valid @RequestBody ProviderUpdateReq req) {
        return Result.ok(providerService.update(id, req));
    }

    /** 逻辑删除供应商，关联 provider_health 一并软删 */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable("id") Long id) {
        providerService.delete(id);
        return Result.ok();
    }

    /** 详情：含关联的 modelConfig 列表与最近一次健康状态 */
    @GetMapping("/{id}")
    public Result<ProviderDetailResp> getDetail(@PathVariable("id") Long id) {
        return Result.ok(providerService.getDetail(id));
    }

    /**
     * 分页列表，支持按协议族与启用状态过滤。
     *
     * <p>page / pageSize 缺省走 {@code PageHelper} 默认值（1 / 20，pageSize 上限 100）。
     *
     * @param providerType 协议族过滤，可空
     * @param enabled      启用状态过滤（0 / 1），可空
     */
    @GetMapping
    public PageResult<ProviderResp> list(
            @RequestParam(value = "providerType", required = false) String providerType,
            @RequestParam(value = "enabled", required = false) Integer enabled,
            @RequestParam(value = "page", required = false) Integer page,
            @RequestParam(value = "pageSize", required = false) Integer pageSize) {
        return providerService.list(providerType, enabled, page, pageSize);
    }

    /**
     * 连通性测试：根据 {@code providerType} 分发到 openai_compatible / anthropic / ollama 各自的探测路径。
     *
     * <p>除 {@code PROVIDER_NOT_FOUND} 外，所有失败（网络、认证、解析）均封装到
     * {@link ConnectionTestResult#getErrorMessage()}，HTTP 状态保持 200，前端可直接渲染结果卡片。
     */
    @PostMapping("/{id}/test-connection")
    public Result<ConnectionTestResult> testConnection(@PathVariable("id") Long id) {
        return Result.ok(providerConnectivityService.test(id));
    }
}
