package com.hify.provider.service;

import com.hify.common.result.PageResult;
import com.hify.provider.dto.req.ProviderCreateReq;
import com.hify.provider.dto.req.ProviderUpdateReq;
import com.hify.provider.dto.resp.ProviderDetailResp;
import com.hify.provider.dto.resp.ProviderResp;

/**
 * LLM 供应商 Service 接口。
 */
public interface ProviderService {

    /**
     * 创建 Provider。会预先校验 {@code name} 在未删除范围内唯一。
     *
     * @param req 创建参数
     * @return 创建后的基础视图
     * @throws com.hify.common.exception.BizException 名称重复时抛 {@link com.hify.common.exception.ErrorCode#PROVIDER_NAME_DUPLICATE}
     */
    ProviderResp create(ProviderCreateReq req);

    /**
     * 全量更新 Provider，校验 {@code name} 在未删除范围内（排除自身）唯一。
     *
     * @param id  主键
     * @param req 更新参数
     * @return 更新后的基础视图
     * @throws com.hify.common.exception.BizException id 不存在时抛 {@link com.hify.common.exception.ErrorCode#PROVIDER_NOT_FOUND}；
     *                                                名称重复时抛 {@link com.hify.common.exception.ErrorCode#PROVIDER_NAME_DUPLICATE}
     */
    ProviderResp update(Long id, ProviderUpdateReq req);

    /**
     * 逻辑删除 Provider，并联动软删关联的 {@code provider_health} 行。
     *
     * @param id 主键
     * @throws com.hify.common.exception.BizException id 不存在时抛 {@link com.hify.common.exception.ErrorCode#PROVIDER_NOT_FOUND}
     */
    void delete(Long id);

    /**
     * 查询详情，返回 provider 自身 + 关联 modelConfig 列表 + 健康状态。
     *
     * @param id 主键
     * @return 详情视图
     * @throws com.hify.common.exception.BizException id 不存在时抛 {@link com.hify.common.exception.ErrorCode#PROVIDER_NOT_FOUND}
     */
    ProviderDetailResp getDetail(Long id);

    /**
     * 分页列表，支持按协议族与启用状态过滤。
     *
     * @param providerType 协议族，null 表示不过滤
     * @param enabled      启用状态，null 表示不过滤
     * @param page         页码，从 1 开始
     * @param pageSize     每页条数，默认 20，上限 100
     * @return 分页结果（基础视图，不含敏感字段）
     */
    PageResult<ProviderResp> list(String providerType, Integer enabled, Integer page, Integer pageSize);
}
