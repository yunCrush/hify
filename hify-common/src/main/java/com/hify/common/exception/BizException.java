package com.hify.common.exception;

import lombok.Getter;

/**
 * 业务异常，继承 RuntimeException，触发 @Transactional 自动回滚。
 *
 * <p>用法：
 * <pre>
 * // 直接使用枚举默认消息
 * throw new BizException(ErrorCode.AGENT_NOT_FOUND);
 *
 * // 自定义消息覆盖枚举默认值（适合动态拼接，如"文档 xxx 解析失败"）
 * throw new BizException(ErrorCode.DOCUMENT_PARSE_FAIL, "文档 " + fileName + " 解析失败");
 *
 * // 包装底层异常，保留原始堆栈
 * throw new BizException(ErrorCode.PROVIDER_CONNECT_FAIL, cause);
 * </pre>
 */
@Getter
public class BizException extends RuntimeException {

    private final ErrorCode errorCode;

    /**
     * 使用枚举默认消息。
     *
     * @param errorCode 错误码枚举
     */
    public BizException(ErrorCode errorCode) {
        super(errorCode.getMessage());
        this.errorCode = errorCode;
    }

    /**
     * 自定义消息覆盖枚举默认值。
     *
     * @param errorCode 错误码枚举（code 仍取自枚举，只覆盖 message）
     * @param message   自定义错误描述
     */
    public BizException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    /**
     * 包装底层异常。
     *
     * @param errorCode 错误码枚举
     * @param cause     原始异常（保留堆栈，便于排查）
     */
    public BizException(ErrorCode errorCode, Throwable cause) {
        super(errorCode.getMessage(), cause);
        this.errorCode = errorCode;
    }

    /** 快捷获取错误码整数值，供全局异常处理器使用。 */
    public int getCode() {
        return errorCode.getCode();
    }
}
