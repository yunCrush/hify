package com.hify.common.util;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.concurrent.TimeUnit;

/**
 * Redis 基础操作工具类，封装 {@link RedisTemplate} 的 get / set / delete / expire。
 *
 * <p>不暴露原始 RedisTemplate，避免业务层直接调用 opsForXxx() 系列方法，
 * 后续若需扩展（如 Hash、List、ZSet），在此追加方法。
 */
@Component
@RequiredArgsConstructor
public class RedisUtil {

    private final RedisTemplate<String, Object> redisTemplate;

    // ── GET ───────────────────────────────────────────

    /**
     * 取值，返回原始对象。
     *
     * @param key 键
     * @return 值，不存在时返回 null
     */
    public Object get(String key) {
        return redisTemplate.opsForValue().get(key);
    }

    /**
     * 取值并按指定类型转换。
     *
     * @param key   键
     * @param clazz 期望类型
     * @param <T>   目标类型
     * @return 值，不存在时返回 null；类型不匹配时抛出 {@link ClassCastException}
     */
    public <T> T get(String key, Class<T> clazz) {
        Object value = redisTemplate.opsForValue().get(key);
        return value == null ? null : clazz.cast(value);
    }

    // ── SET ───────────────────────────────────────────

    /**
     * 设置永久值。
     *
     * @param key   键
     * @param value 值
     */
    public void set(String key, Object value) {
        redisTemplate.opsForValue().set(key, value);
    }

    /**
     * 设置带过期时间的值。
     *
     * @param key     键
     * @param value   值
     * @param timeout 过期时长
     * @param unit    时间单位
     */
    public void set(String key, Object value, long timeout, TimeUnit unit) {
        redisTemplate.opsForValue().set(key, value, timeout, unit);
    }

    // ── DELETE ────────────────────────────────────────

    /**
     * 删除单个键。
     *
     * @param key 键
     * @return 是否真的删除（key 不存在返回 false）
     */
    public boolean delete(String key) {
        return Boolean.TRUE.equals(redisTemplate.delete(key));
    }

    /**
     * 批量删除。
     *
     * @param keys 键集合
     * @return 实际删除的数量
     */
    public long delete(Collection<String> keys) {
        Long count = redisTemplate.delete(keys);
        return count == null ? 0L : count;
    }

    // ── EXPIRE ────────────────────────────────────────

    /**
     * 设置或刷新过期时间。
     *
     * @param key     键
     * @param timeout 过期时长
     * @param unit    时间单位
     * @return 是否设置成功（key 不存在返回 false）
     */
    public boolean expire(String key, long timeout, TimeUnit unit) {
        return Boolean.TRUE.equals(redisTemplate.expire(key, timeout, unit));
    }
}
