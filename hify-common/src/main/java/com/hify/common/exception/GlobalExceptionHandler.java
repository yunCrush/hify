package com.hify.common.exception;

import com.hify.common.result.Result;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.Map;
import java.util.stream.Collectors;

/**
 * 全局异常处理器，所有 Controller 抛出的异常统一在此转换为 {@link Result} 响应体。
 *
 * <p>处理优先级（Spring 按异常类型最具体匹配）：
 * <ol>
 *   <li>{@link BizException} 业务异常 → 取异常携带的错误码与消息</li>
 *   <li>{@link MethodArgumentNotValidException} 参数校验失败 → 拼接全部字段错误</li>
 *   <li>{@link NoResourceFoundException} 静态资源未找到 → 返回 404，不打 ERROR 日志</li>
 *   <li>兜底 {@link Exception} → 统一返回系统内部错误，并打印完整堆栈</li>
 * </ol>
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * 业务异常处理：返回异常携带的错误码与消息。
     *
     * @param e 业务异常实例
     * @return 失败响应，data 为 null
     */
    @ExceptionHandler(BizException.class)
    public Result<Void> handleBizException(BizException e) {
        log.warn("业务异常: code={}, message={}", e.getCode(), e.getMessage());
        return Result.fail(e.getCode(), e.getMessage());
    }

    /**
     * 参数校验失败处理：将 BindingResult 中的字段错误拼接为单条消息返回。
     *
     * @param e 参数校验异常
     * @return 失败响应，错误码 {@link ErrorCode#PARAM_INVALID}
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public Result<Void> handleMethodArgumentNotValid(MethodArgumentNotValidException e) {
        String message = e.getBindingResult().getFieldErrors().stream()
                .map(err -> err.getField() + ": " + err.getDefaultMessage())
                .collect(Collectors.joining("; "));
        log.warn("参数校验失败: {}", message);
        return Result.fail(ErrorCode.PARAM_INVALID.getCode(), message);
    }

    /**
     * 静态资源未找到（如浏览器自动请求 favicon.ico）：返回 HTTP 404，不打 ERROR 日志。
     *
     * <p>不走 {@link Result} 包装，因为请求方期望的是二进制资源而非 JSON。
     */
    @ExceptionHandler(NoResourceFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public void handleNoResource(NoResourceFoundException e) {
        log.debug("静态资源未找到: {}", e.getResourcePath());
    }

    /**
     * DB 唯一约束冲突映射表：constraint 名 → 业务错误码。
     *
     * <p>当 Service 层 pre-check 与并发 INSERT 之间发生 race，DB 的 UK 兜住冲突后，
     * 本表负责把不友好的 {@link DuplicateKeyException} 翻译成具体的业务错误码。
     * 新增唯一约束时同步在此登记即可，无需改动 Service 代码。
     */
    private static final Map<String, ErrorCode> UK_TO_ERROR_CODE = Map.of(
            "uk_provider_name", ErrorCode.PROVIDER_NAME_DUPLICATE,
            "uk_provider_code", ErrorCode.PROVIDER_CODE_DUPLICATE
    );

    /**
     * DB 唯一约束冲突处理：解析约束名映射到具体错误码，未登记的约束走通用提示。
     *
     * <p>仅作为 race 兜底——正常路径上 Service 的 pre-check 已经过滤了 99% 的重复，
     * 仅在两次并发 INSERT 之间才会触发本分支。
     *
     * @param e Spring 包装的唯一约束冲突异常
     * @return 失败响应，错误码取自 {@link #UK_TO_ERROR_CODE} 命中项，否则 {@link ErrorCode#PARAM_INVALID}
     */
    @ExceptionHandler(DuplicateKeyException.class)
    public Result<Void> handleDuplicateKey(DuplicateKeyException e) {
        String msg = e.getMessage() == null ? "" : e.getMessage();
        for (Map.Entry<String, ErrorCode> entry : UK_TO_ERROR_CODE.entrySet()) {
            if (msg.contains(entry.getKey())) {
                log.warn("唯一约束冲突: constraint={}", entry.getKey());
                return Result.fail(entry.getValue());
            }
        }
        log.warn("唯一约束冲突（未登记）: {}", msg);
        return Result.fail(ErrorCode.PARAM_INVALID.getCode(), "数据已存在，违反唯一性约束");
    }

    /**
     * 兜底异常处理：未预料的运行时错误统一返回系统内部错误，日志记录完整堆栈。
     *
     * @param e 未捕获的异常
     * @return 失败响应，错误码 {@link ErrorCode#SYSTEM_ERROR}
     */
    @ExceptionHandler(Exception.class)
    public Result<Void> handleException(Exception e) {
        log.error("系统内部错误", e);
        return Result.fail(ErrorCode.SYSTEM_ERROR);
    }
}
