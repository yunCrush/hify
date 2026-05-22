package com.hify.provider.controller;

import com.hify.common.result.PageResult;
import com.hify.common.result.Result;
import com.hify.provider.dto.req.DemoItemCreateReq;
import com.hify.provider.dto.req.DemoItemUpdateReq;
import com.hify.provider.dto.resp.DemoItemResp;
import com.hify.provider.service.DemoItemService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * DemoItem CRUD（架构验证用）。
 *
 * <p>路径 {@code /api/v1/demo-items} 遵循 CLAUDE.md 6.1 RESTful 规范：
 * 资源名复数、kebab-case、统一前缀 {@code /api/v1}。
 */
@RestController
@RequestMapping("/api/v1/demo-items")
@RequiredArgsConstructor
public class DemoItemController {

    private final DemoItemService demoItemService;

    /** 创建 */
    @PostMapping
    public Result<DemoItemResp> create(@Valid @RequestBody DemoItemCreateReq req) {
        return Result.ok(demoItemService.create(req));
    }

    /** 全量更新 */
    @PutMapping("/{id}")
    public Result<DemoItemResp> update(@PathVariable("id") Long id,
                                       @Valid @RequestBody DemoItemUpdateReq req) {
        return Result.ok(demoItemService.update(id, req));
    }

    /** 删除（逻辑删除） */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable("id") Long id) {
        demoItemService.delete(id);
        return Result.ok();
    }

    /** 详情 */
    @GetMapping("/{id}")
    public Result<DemoItemResp> getById(@PathVariable("id") Long id) {
        return Result.ok(demoItemService.getById(id));
    }

    /** 分页列表（PageResult 本身已是 Result 子类，直接返回） */
    @GetMapping
    public PageResult<DemoItemResp> page(
            @RequestParam("page") Integer page,
            @RequestParam("pageSize") Integer pageSize) {
        return demoItemService.page(page, pageSize);
    }
}
