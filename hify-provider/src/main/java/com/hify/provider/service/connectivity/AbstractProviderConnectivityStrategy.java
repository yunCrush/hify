package com.hify.provider.service.connectivity;

import com.hify.provider.entity.Provider;

import java.util.Map;

/**
 * {@link ProviderConnectivityStrategy} 的公共基类，收敛各实现类都会用到的"读 authConfig / extraConfig
 * 单个字段"和"URL 末尾斜杠规范化"等小工具，避免每个策略类重复写。
 */
public abstract class AbstractProviderConnectivityStrategy implements ProviderConnectivityStrategy {

    /** 从 {@code authConfig.apiKey} 读出明文 Key；缺失则返回空串（由调用方决定是否兜底） */
    protected String readApiKey(Provider provider) {
        return readString(provider.getAuthConfig(), "apiKey", "");
    }

    /** 从 {@code extraConfig} 读字符串字段；缺失/为 null 时返回 {@code defaultValue} */
    protected String readExtraString(Provider provider, String key, String defaultValue) {
        return readString(provider.getExtraConfig(), key, defaultValue);
    }

    /** 去掉 URL 末尾多余的 {@code /}，便于安全拼接 path */
    protected String trimTrailingSlash(String url) {
        if (url == null || url.isEmpty()) {
            return "";
        }
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    private static String readString(Map<String, Object> map, String key, String defaultValue) {
        if (map == null) {
            return defaultValue;
        }
        Object v = map.get(key);
        return v == null ? defaultValue : v.toString();
    }
}
