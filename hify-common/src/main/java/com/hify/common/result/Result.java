package com.hify.common.result;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.hify.common.exception.ErrorCode;
import lombok.Getter;

/**
 * 统一响应体，所有接口返回此类型。
 *
 * @param <T> 业务数据类型
 */
@Getter
public class Result<T> {

    private final int code;
    private final String message;
    private final T data;

    /**
     * Jackson 反序列化入口（Spring Cache 从 Redis 读回 Result 时走此构造）。
     *
     * <p>使用 {@link JsonCreator} + {@link JsonProperty} 显式声明字段映射，避免依赖
     * {@code -parameters} 编译标志（同 CLAUDE.md §6.6/§6.7 的思路）。
     */
    @JsonCreator
    protected Result(@JsonProperty("code") int code,
                     @JsonProperty("message") String message,
                     @JsonProperty("data") T data) {
        this.code = code;
        this.message = message;
        this.data = data;
    }

    // ── 成功 ──────────────────────────────────────────

    /** 无数据的成功响应 */
    public static <T> Result<T> ok() {
        return new Result<>(200, "success", null);
    }

    /** 携带业务数据的成功响应 */
    public static <T> Result<T> ok(T data) {
        return new Result<>(200, "success", data);
    }

    // ── 失败 ──────────────────────────────────────────

    /** 按枚举错误码返回失败响应 */
    public static <T> Result<T> fail(ErrorCode errorCode) {
        return new Result<>(errorCode.getCode(), errorCode.getMessage(), null);
    }

    /** 自定义错误码和消息（用于动态拼接错误信息的场景） */
    public static <T> Result<T> fail(int code, String message) {
        return new Result<>(code, message, null);
    }

    /**
     * 是否成功响应，仅供后端代码内部判断使用，
     * {@link JsonIgnore} 避免被序列化到响应体（CLAUDE.md 6.2 只允许 code/message/data 三字段）。
     */
    @JsonIgnore
    public boolean isSuccess() {
        return this.code == 200;
    }
}
