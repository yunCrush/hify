package com.hify.common.result;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;

import java.util.Collections;
import java.util.List;

/**
 * 分页响应体，继承 Result，data 字段存储列表数据，额外携带分页元信息。
 *
 * <p>序列化后结构：
 * <pre>
 * {
 *   "code": 200,
 *   "message": "success",
 *   "data": [...],
 *   "total": 100,
 *   "page": 1,
 *   "size": 20
 * }
 * </pre>
 *
 * @param <T> 列表元素类型
 */
@Getter
public class PageResult<T> extends Result<List<T>> {

    /** 总记录数 */
    private final long total;
    /** 当前页码（从 1 开始） */
    private final int page;
    /** 每页条数 */
    private final int size;

    /**
     * Jackson 反序列化入口（Spring Cache 从 Redis 读回 PageResult 时走此构造）。
     *
     * <p>序列化形态见类注释；此处 6 个字段对应 {@code Result} 的 code/message/data 与
     * 自身的 total/page/size。{@link JsonCreator} + {@link JsonProperty} 明确告诉 Jackson
     * 该构造负责反序列化，避免 final 字段 + 无默认构造导致的 "no Creators" 错误。
     */
    @JsonCreator
    private PageResult(@JsonProperty("code") int code,
                       @JsonProperty("message") String message,
                       @JsonProperty("data") List<T> list,
                       @JsonProperty("total") long total,
                       @JsonProperty("page") int page,
                       @JsonProperty("size") int size) {
        super(code, message, list != null ? list : Collections.emptyList());
        this.total = total;
        this.page = page;
        this.size = size;
    }

    /**
     * 构造分页响应。
     *
     * @param list  当前页数据列表，为 null 时自动转为空列表
     * @param total 总记录数
     * @param page  当前页码（从 1 开始）
     * @param size  每页条数
     */
    public static <T> PageResult<T> of(List<T> list, long total, int page, int size) {
        return new PageResult<>(200, "success", list, total, page, size);
    }
}
