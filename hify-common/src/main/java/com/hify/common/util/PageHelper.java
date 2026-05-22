package com.hify.common.util;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.hify.common.result.PageResult;

import java.util.List;
import java.util.function.Function;

/**
 * 分页参数与结果转换工具。
 *
 * <p>覆盖前端 → 数据库 → 响应体三段链路的两次转换：
 * <ol>
 *   <li>前端入参（page, pageSize） → MyBatis-Plus {@link Page}</li>
 *   <li>MyBatis-Plus {@link IPage} 查询结果 → 统一 {@link PageResult}</li>
 * </ol>
 *
 * <p>注意：本工具不做 OFFSET 深度上限（CLAUDE.md 4.3 的 10000 限制），
 * 该校验属于业务策略，应由 Service 层调用 {@link com.hify.common.exception.ErrorCode#PAGE_LIMIT_EXCEEDED}
 * 处理。
 */
public final class PageHelper {

    /** 默认页码 */
    public static final int DEFAULT_PAGE = 1;
    /** 默认每页条数 */
    public static final int DEFAULT_PAGE_SIZE = 20;
    /** 每页条数上限（CLAUDE.md 6.3 接口规范） */
    public static final int MAX_PAGE_SIZE = 100;

    private PageHelper() {
        // 工具类，禁止实例化
    }

    /**
     * 将前端分页参数转为 MyBatis-Plus 的 {@link Page} 对象。
     *
     * <p>容错规则：
     * <ul>
     *   <li>{@code page} 为 null 或 ≤ 0 → 取 {@link #DEFAULT_PAGE}</li>
     *   <li>{@code pageSize} 为 null 或 ≤ 0 → 取 {@link #DEFAULT_PAGE_SIZE}</li>
     *   <li>{@code pageSize} 超出 {@link #MAX_PAGE_SIZE} → 静默截断</li>
     * </ul>
     *
     * @param page     页码，从 1 开始
     * @param pageSize 每页条数
     * @param <T>      记录类型
     * @return MyBatis-Plus 分页对象
     */
    public static <T> Page<T> toPage(Integer page, Integer pageSize) {
        int p = (page == null || page < 1) ? DEFAULT_PAGE : page;
        int s = (pageSize == null || pageSize < 1)
                ? DEFAULT_PAGE_SIZE
                : Math.min(pageSize, MAX_PAGE_SIZE);
        return new Page<>(p, s);
    }

    /**
     * 将 MyBatis-Plus 查询结果直接转为统一 {@link PageResult}，类型保持不变。
     *
     * <p>适用于 Mapper 查询结果就是目标响应类型的简单场景；
     * 若需 Entity → DTO 转换，使用 {@link #toPageResult(IPage, Function)} 重载。
     *
     * @param page MyBatis-Plus 分页查询结果
     * @param <T>  记录类型
     * @return 统一分页响应
     */
    public static <T> PageResult<T> toPageResult(IPage<T> page) {
        return PageResult.of(
                page.getRecords(),
                page.getTotal(),
                (int) page.getCurrent(),
                (int) page.getSize()
        );
    }

    /**
     * 转换并映射：先把 {@link IPage} 中每条记录通过 mapper 转为目标类型，
     * 再包装为 {@link PageResult}。
     *
     * <p>典型场景：Mapper 返回 Entity，Controller 需要返回 DTO。
     *
     * <pre>{@code
     * Page<Provider> page = providerMapper.selectPage(PageHelper.toPage(p, s), wrapper);
     * return PageHelper.toPageResult(page, this::toResp);
     * }</pre>
     *
     * @param page   MyBatis-Plus 分页查询结果
     * @param mapper 单条记录的转换函数
     * @param <S>    源类型（如 Entity）
     * @param <T>    目标类型（如 DTO）
     * @return 统一分页响应
     */
    public static <S, T> PageResult<T> toPageResult(IPage<S> page, Function<S, T> mapper) {
        List<T> list = page.getRecords().stream().map(mapper).toList();
        return PageResult.of(
                list,
                page.getTotal(),
                (int) page.getCurrent(),
                (int) page.getSize()
        );
    }
}
