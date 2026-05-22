package com.hify.common.exception;

/**
 * LLM HTTP 调用异常，区分超时、认证失败、限流三类可处理场景。
 *
 * <p>由 {@link com.hify.common.http.LlmHttpClient} 统一抛出，调用方可按 {@link ErrorType} 决策重试或降级策略。
 */
public class LlmApiException extends RuntimeException {

    public enum ErrorType {
        /** 连接或读取超时 */
        TIMEOUT,
        /** HTTP 401：API Key 无效或过期 */
        AUTH_FAILED,
        /** HTTP 429：请求频率超限 */
        RATE_LIMITED,
        /** 其他未预期错误 */
        UNKNOWN
    }

    private final ErrorType errorType;
    /** HTTP 响应状态码，无法获取时为 0 */
    private final int httpStatus;

    public LlmApiException(ErrorType errorType, String message, Throwable cause) {
        super(message, cause);
        this.errorType = errorType;
        this.httpStatus = 0;
    }

    public LlmApiException(ErrorType errorType, int httpStatus, String message, Throwable cause) {
        super(message, cause);
        this.errorType = errorType;
        this.httpStatus = httpStatus;
    }

    public ErrorType getErrorType() {
        return errorType;
    }

    public int getHttpStatus() {
        return httpStatus;
    }
}
