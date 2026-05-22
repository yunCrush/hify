package com.hify.provider.dto.req;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 更新 DemoItem 的请求参数（全量更新）。
 */
@Data
public class DemoItemUpdateReq {

    @NotBlank(message = "name 不能为空")
    @Size(max = 128, message = "name 长度不能超过 128")
    private String name;

    @NotNull(message = "status 不能为空")
    @Min(value = 0, message = "status 必须 ≥ 0")
    private Integer status;
}
