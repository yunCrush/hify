package com.hify.app.controller;

import com.hify.common.result.Result;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 业务级健康检查接口。
 *
 * <p>与 Spring Boot Actuator 的 {@code /actuator/health} 区分：
 * <ul>
 *   <li>Actuator 路径属于基础设施层（DB/Redis/磁盘），无 {@link Result} 包装，运维方使用</li>
 *   <li>本接口属于业务路径，走统一鉴权与 {@code Result<T>} 响应体规范，前端使用</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/v1/health")
public class HealthController {

    /**
     * 健康检查。
     *
     * @return status + timestamp 的扁平 Map（timestamp 由全局 JacksonConfig 序列化为 yyyy-MM-dd'T'HH:mm:ss）
     */
    @GetMapping
    public Result<Map<String, Object>> health() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("status", "UP");
        data.put("timestamp", LocalDateTime.now());
        return Result.ok(data);
    }
}
