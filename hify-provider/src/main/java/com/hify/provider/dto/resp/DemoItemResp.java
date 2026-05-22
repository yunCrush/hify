package com.hify.provider.dto.resp;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * DemoItem 响应 DTO。
 *
 * <p>对外暴露的字段视图，不含 deleted 等内部字段。
 */
@Data
public class DemoItemResp {

    private Long id;
    private String name;
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
