package com.hify.provider.service;

import com.hify.common.result.PageResult;
import com.hify.provider.dto.req.DemoItemCreateReq;
import com.hify.provider.dto.req.DemoItemUpdateReq;
import com.hify.provider.dto.resp.DemoItemResp;

/**
 * DemoItem 服务接口（架构验证用）。
 */
public interface DemoItemService {

    /**
     * 创建 DemoItem。
     *
     * @param req 创建参数
     * @return 创建后的实体（含自增 id 与时间戳）
     */
    DemoItemResp create(DemoItemCreateReq req);

    /**
     * 全量更新 DemoItem。
     *
     * @param id  主键
     * @param req 更新参数
     * @return 更新后的实体
     * @throws com.hify.common.exception.BizException 当 id 不存在时抛出 NOT_FOUND
     */
    DemoItemResp update(Long id, DemoItemUpdateReq req);

    /**
     * 逻辑删除 DemoItem。
     *
     * @param id 主键
     * @throws com.hify.common.exception.BizException 当 id 不存在时抛出 NOT_FOUND
     */
    void delete(Long id);

    /**
     * 按主键查询。
     *
     * @param id 主键
     * @return DemoItem
     * @throws com.hify.common.exception.BizException 当 id 不存在时抛出 NOT_FOUND
     */
    DemoItemResp getById(Long id);

    /**
     * 分页查询，按 id 倒序。
     *
     * @param page     页码（从 1 开始）
     * @param pageSize 每页条数（默认 20，上限 100）
     * @return 分页结果
     */
    PageResult<DemoItemResp> page(Integer page, Integer pageSize);
}
