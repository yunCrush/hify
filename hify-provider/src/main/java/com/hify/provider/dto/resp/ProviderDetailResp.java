package com.hify.provider.dto.resp;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

/**
 * Provider 详情响应（含 {@code authConfig}、{@code extraConfig}、模型清单与健康状态）。
 *
 * <p><strong>安全：</strong>{@link #authConfig} 字段后续接入加密 / 脱敏时应在 Service 层
 * 完成密钥替换为 {@code ****abcd} 形式后再写入此对象。当前未加密阶段直接透传。
 */
@EqualsAndHashCode(callSuper = true)
@Data
public class ProviderDetailResp extends ProviderResp implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 鉴权配置 JSON（后续接入加密后需脱敏） */
    private Map<String, Object> authConfig;

    /** 协议特有配置 JSON */
    private Map<String, Object> extraConfig;

    /** 该 provider 下的全部模型清单（包含未启用项，按 sortOrder 升序） */
    private List<ModelConfigResp> models;

    /** 健康状态；未做过检测时为 null */
    private ProviderHealthResp health;
}
