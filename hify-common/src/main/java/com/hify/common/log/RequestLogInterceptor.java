package com.hify.common.log;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.UUID;

/**
 * 请求日志拦截器。
 *
 * <ul>
 *   <li>preHandle：生成 traceId 写入 MDC，记录请求开始时间
 *   <li>afterCompletion：记录 method、path、status、耗时；慢请求（>1s）升级为 WARN
 *   <li>afterCompletion：清理 MDC，防止线程池复用时 traceId 泄漏
 * </ul>
 */
@Slf4j
@Component
public class RequestLogInterceptor implements HandlerInterceptor {

    private static final String START_TIME_ATTR = "reqStartTime";
    private static final long SLOW_REQUEST_THRESHOLD_MS = 1_000L;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        MDC.put("traceId", generateTraceId());
        request.setAttribute(START_TIME_ATTR, System.currentTimeMillis());
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        try {
            long elapsed = System.currentTimeMillis() - (long) request.getAttribute(START_TIME_ATTR);
            String method = request.getMethod();
            String path   = request.getRequestURI();
            int    status = response.getStatus();

            if (elapsed >= SLOW_REQUEST_THRESHOLD_MS) {
                log.warn("[REQ] {} {} {} {}ms (slow)", method, path, status, elapsed);
            } else {
                log.info("[REQ] {} {} {} {}ms", method, path, status, elapsed);
            }
        } finally {
            MDC.clear();
        }
    }

    private String generateTraceId() {
        String uuid = UUID.randomUUID().toString().replace("-", "");
        return uuid.substring(0, 16);
    }
}
