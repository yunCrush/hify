package com.hify.provider.dto.req;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.Map;

/**
 * 全量更新 Provider 的请求参数（PUT 语义，所有字段均必传）。
 */
@Data
public class ProviderUpdateReq {

    @NotBlank(message = "code 不能为空")
    @Size(max = 64, message = "code 长度不能超过 64")
    private String code;

    @NotBlank(message = "name 不能为空")
    @Size(max = 128, message = "name 长度不能超过 128")
    private String name;

    @NotBlank(message = "providerType 不能为空")
    @Size(max = 32, message = "providerType 长度不能超过 32")
    private String providerType;

    @NotBlank(message = "baseUrl 不能为空")
    @Size(max = 512, message = "baseUrl 长度不能超过 512")
    private String baseUrl;

    @NotBlank(message = "authType 不能为空")
    @Size(max = 32, message = "authType 长度不能超过 32")
    private String authType;

    @NotNull(message = "authConfig 不能为空")
    private Map<String, Object> authConfig;

    private Map<String, Object> extraConfig;

    @NotNull(message = "enabled 不能为空")
    private Integer enabled;

    @NotNull(message = "sortOrder 不能为空")
    private Integer sortOrder;

    @Size(max = 512, message = "remark 长度不能超过 512")
    private String remark;
}
