package com.hify.common.http;

import com.hify.common.exception.LlmApiException;
import lombok.extern.slf4j.Slf4j;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.InterruptedIOException;
import java.net.InetSocketAddress;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * LLM HTTP 客户端。
 *
 * <ul>
 *   <li>普通请求（{@link #post}）：RestTemplate，读超时 60s
 *   <li>流式请求（{@link #stream}）：OkHttp，读超时 120s
 * </ul>
 *
 * <p>所有请求记录 URL / 耗时 / 状态码；异常统一包装为 {@link LlmApiException}。
 */
@Slf4j
@Component
public class LlmHttpClient {

    private static final int CONNECT_TIMEOUT_MS = 5_000;
    private static final int POST_READ_TIMEOUT_MS = 60_000;
    private static final int STREAM_READ_TIMEOUT_MS = 120_000;

    private static final MediaType JSON = MediaType.get("application/json; charset=utf-8");

    private final RestTemplate restTemplate;
    private final OkHttpClient okHttpClient;

    public LlmHttpClient() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(CONNECT_TIMEOUT_MS);
        factory.setReadTimeout(POST_READ_TIMEOUT_MS);
        this.restTemplate = new RestTemplate(factory);

        this.okHttpClient = new OkHttpClient.Builder()
                .connectTimeout(CONNECT_TIMEOUT_MS, TimeUnit.MILLISECONDS)
                .readTimeout(STREAM_READ_TIMEOUT_MS, TimeUnit.MILLISECONDS)
                .build();
    }

    /**
     * 发送 JSON POST 请求，返回响应体字符串。
     *
     * @param url     请求地址
     * @param headers 请求头（如 Authorization、Content-Type）
     * @param body    JSON 请求体
     * @return 响应体字符串
     * @throws LlmApiException TIMEOUT / AUTH_FAILED / RATE_LIMITED / UNKNOWN
     */
    public String post(String url, Map<String, String> headers, String body) {
        HttpHeaders httpHeaders = toHttpHeaders(headers);
        HttpEntity<String> entity = new HttpEntity<>(body, httpHeaders);

        long start = System.currentTimeMillis();
        try {
            ResponseEntity<String> response = restTemplate.exchange(url, HttpMethod.POST, entity, String.class);
            long elapsed = System.currentTimeMillis() - start;
            log.info("[LLM] POST {} → {} ({}ms)", url, response.getStatusCode().value(), elapsed);
            return response.getBody();
        } catch (ResourceAccessException e) {
            long elapsed = System.currentTimeMillis() - start;
            if (e.getCause() instanceof SocketTimeoutException) {
                log.warn("[LLM] POST {} → TIMEOUT ({}ms)", url, elapsed);
                throw new LlmApiException(LlmApiException.ErrorType.TIMEOUT, "LLM 请求超时: " + url, e);
            }
            log.error("[LLM] POST {} → ERROR ({}ms): {}", url, elapsed, e.getMessage());
            throw new LlmApiException(LlmApiException.ErrorType.UNKNOWN, "LLM 请求失败: " + url, e);
        } catch (HttpClientErrorException e) {
            long elapsed = System.currentTimeMillis() - start;
            int statusCode = e.getStatusCode().value();
            log.warn("[LLM] POST {} → {} ({}ms)", url, statusCode, elapsed);
            throw toApiException(statusCode, url, e);
        }
    }

    /**
     * 发送流式 JSON POST 请求，逐行回调响应内容。
     *
     * <p>适用于 SSE / NDJSON 格式的流式响应，每读到一行非空内容即触发 {@code callback}。
     *
     * @param url      请求地址
     * @param headers  请求头
     * @param body     JSON 请求体
     * @param callback 逐行回调，参数为原始行字符串（含 "data: " 前缀，由上层解析）
     * @throws LlmApiException TIMEOUT / AUTH_FAILED / RATE_LIMITED / UNKNOWN
     */
    public void stream(String url, Map<String, String> headers, String body, Consumer<String> callback) {
        Request request = buildOkHttpRequest(url, headers, body);

        long start = System.currentTimeMillis();
        try (Response response = okHttpClient.newCall(request).execute()) {
            int statusCode = response.code();
            long elapsed = System.currentTimeMillis() - start;

            if (!response.isSuccessful()) {
                log.warn("[LLM] STREAM {} → {} ({}ms)", url, statusCode, elapsed);
                throw toApiException(statusCode, url, null);
            }

            log.info("[LLM] STREAM {} → {} ({}ms, streaming...)", url, statusCode, elapsed);

            ResponseBody responseBody = response.body();
            if (responseBody == null) {
                return;
            }
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(responseBody.byteStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (!line.isEmpty()) {
                        callback.accept(line);
                    }
                }
            }
        } catch (SocketTimeoutException e) {
            long elapsed = System.currentTimeMillis() - start;
            log.warn("[LLM] STREAM {} → TIMEOUT ({}ms)", url, elapsed);
            throw new LlmApiException(LlmApiException.ErrorType.TIMEOUT, "LLM 流式请求超时: " + url, e);
        } catch (LlmApiException e) {
            throw e;
        } catch (IOException e) {
            long elapsed = System.currentTimeMillis() - start;
            log.error("[LLM] STREAM {} → ERROR ({}ms): {}", url, elapsed, e.getMessage());
            throw new LlmApiException(LlmApiException.ErrorType.UNKNOWN, "LLM 流式请求失败: " + url, e);
        }
    }

    /**
     * 发送 GET 请求，支持每次调用自定义总超时（覆盖类级默认值）。
     *
     * <p>典型用途：模型清单查询（如连通性测试 {@code GET /v1/models}、Ollama {@code GET /api/tags}），
     * 这类轻量探测不应复用 60s/120s 的长超时。
     *
     * <p>实现：基于 OkHttp 的 {@code callTimeout}（覆盖 DNS+connect+read 总时长），
     * 通过 {@code newBuilder()} 共享连接池但启用独立超时。
     *
     * @param url            请求地址
     * @param headers        请求头
     * @param timeoutSeconds 总调用超时（秒）
     * @return 响应体字符串
     * @throws LlmApiException TIMEOUT / AUTH_FAILED / RATE_LIMITED / UNKNOWN
     */
    public String get(String url, Map<String, String> headers, int timeoutSeconds) {
        Request.Builder builder = new Request.Builder().url(url).get();
        if (headers != null) {
            headers.forEach(builder::header);
        }
        java.net.Proxy proxy = new java.net.Proxy(java.net.Proxy.Type.HTTP, new InetSocketAddress("127.0.0.1", 7890));
        OkHttpClient client = okHttpClient.newBuilder()
                .proxy(proxy)
                .callTimeout(timeoutSeconds, TimeUnit.SECONDS)
                .build();

        long start = System.currentTimeMillis();
        try (Response response = client.newCall(builder.build()).execute()) {
            int statusCode = response.code();
            long elapsed = System.currentTimeMillis() - start;
            if (!response.isSuccessful()) {
                log.warn("[LLM] GET {} → {} ({}ms)", url, statusCode, elapsed);
                throw toApiException(statusCode, url, null);
            }
            ResponseBody body = response.body();
            String responseBody = body == null ? "" : body.string();
            log.info("[LLM] GET {} → {} ({}ms)", url, statusCode, elapsed);
            return responseBody;
        } catch (InterruptedIOException e) {
            // SocketTimeoutException 是 InterruptedIOException 的子类，
            // 因此 callTimeout（InterruptedIOException("timeout")）与 connect/read 超时
            // （SocketTimeoutException）均落入本分支。
            long elapsed = System.currentTimeMillis() - start;
            log.warn("[LLM] GET {} → TIMEOUT ({}ms)", url, elapsed);
            throw new LlmApiException(LlmApiException.ErrorType.TIMEOUT, "LLM GET 超时: " + url, e);
        } catch (LlmApiException e) {
            throw e;
        } catch (IOException e) {
            long elapsed = System.currentTimeMillis() - start;
            log.error("[LLM] GET {} → ERROR ({}ms): {}", url, elapsed, e.getMessage());
            throw new LlmApiException(LlmApiException.ErrorType.UNKNOWN, "LLM GET 失败: " + url, e);
        }
    }

    private HttpHeaders toHttpHeaders(Map<String, String> headers) {
        HttpHeaders httpHeaders = new HttpHeaders();
        if (headers != null) {
            headers.forEach(httpHeaders::set);
        }
        return httpHeaders;
    }

    private Request buildOkHttpRequest(String url, Map<String, String> headers, String body) {
        Request.Builder builder = new Request.Builder().url(url);
        if (headers != null) {
            headers.forEach(builder::header);
        }
        builder.post(RequestBody.create(body, JSON));
        return builder.build();
    }

    private LlmApiException toApiException(int statusCode, String url, Throwable cause) {
        if (statusCode == HttpStatus.UNAUTHORIZED.value()) {
            return new LlmApiException(LlmApiException.ErrorType.AUTH_FAILED, statusCode,
                    "LLM 认证失败: " + url, cause);
        }
        if (statusCode == HttpStatus.TOO_MANY_REQUESTS.value()) {
            return new LlmApiException(LlmApiException.ErrorType.RATE_LIMITED, statusCode,
                    "LLM 请求频率超限: " + url, cause);
        }
        return new LlmApiException(LlmApiException.ErrorType.UNKNOWN, statusCode,
                "LLM HTTP 错误 " + statusCode + ": " + url, cause);
    }
}
