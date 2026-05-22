package com.hify.provider.dto.resp;

import lombok.Data;

import java.io.Serializable;

/**
 * 供应商连通性测试结果。
 *
 * <p>由 {@code POST /api/v1/providers/{id}/test-connection} 返回。
 * 成功时 {@link #modelCount} 反映上游 {@code /v1/models} 或 {@code /api/tags} 端点返回的模型数量；
 * 失败时 {@link #errorMessage} 给出可读的失败原因。
 */
@Data
public class ConnectionTestResult implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 是否连通成功 */
    private boolean success;

    /** 调用耗时（毫秒），无论成功失败均记录 */
    private long latencyMs;

    /** 上游返回的模型数量，失败时为 0 */
    private int modelCount;

    /** 失败原因摘要，成功时为空字符串 */
    private String errorMessage;

    /** 成功结果构造 */
    public static ConnectionTestResult ok(long latencyMs, int modelCount) {
        ConnectionTestResult r = new ConnectionTestResult();
        r.success = true;
        r.latencyMs = latencyMs;
        r.modelCount = modelCount;
        r.errorMessage = "";
        return r;
    }

    /** 失败结果构造 */
    public static ConnectionTestResult fail(long latencyMs, String errorMessage) {
        ConnectionTestResult r = new ConnectionTestResult();
        r.success = false;
        r.latencyMs = latencyMs;
        r.modelCount = 0;
        r.errorMessage = errorMessage == null ? "" : errorMessage;
        return r;
    }
}
