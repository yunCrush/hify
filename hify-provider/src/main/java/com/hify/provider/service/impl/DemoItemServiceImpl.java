package com.hify.provider.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.hify.common.exception.BizException;
import com.hify.common.exception.ErrorCode;
import com.hify.common.result.PageResult;
import com.hify.common.util.PageHelper;
import com.hify.provider.dto.req.DemoItemCreateReq;
import com.hify.provider.dto.req.DemoItemUpdateReq;
import com.hify.provider.dto.resp.DemoItemResp;
import com.hify.provider.entity.DemoItem;
import com.hify.provider.mapper.DemoItemMapper;
import com.hify.provider.service.DemoItemService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class DemoItemServiceImpl implements DemoItemService {

    private final DemoItemMapper demoItemMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DemoItemResp create(DemoItemCreateReq req) {
        DemoItem entity = new DemoItem();
        BeanUtils.copyProperties(req, entity);
        demoItemMapper.insert(entity);
        return toResp(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DemoItemResp update(Long id, DemoItemUpdateReq req) {
        DemoItem existing = demoItemMapper.selectById(id);
        if (existing == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "DemoItem 不存在: id=" + id);
        }
        BeanUtils.copyProperties(req, existing);
        demoItemMapper.updateById(existing);
        return toResp(existing);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        DemoItem existing = demoItemMapper.selectById(id);
        if (existing == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "DemoItem 不存在: id=" + id);
        }
        demoItemMapper.deleteById(id);
    }

    @Override
    public DemoItemResp getById(Long id) {
        DemoItem entity = demoItemMapper.selectById(id);
        if (entity == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "DemoItem 不存在: id=" + id);
        }
        return toResp(entity);
    }

    @Override
    public PageResult<DemoItemResp> page(Integer page, Integer pageSize) {
        Page<DemoItem> p = PageHelper.toPage(page, pageSize);
        LambdaQueryWrapper<DemoItem> wrapper = new LambdaQueryWrapper<DemoItem>()
                .orderByDesc(DemoItem::getId);
        p = demoItemMapper.selectPage(p, wrapper);
        return PageHelper.toPageResult(p, this::toResp);
    }

    /** Entity → Resp 单条转换 */
    private DemoItemResp toResp(DemoItem entity) {
        DemoItemResp resp = new DemoItemResp();
        BeanUtils.copyProperties(entity, resp);
        return resp;
    }
}
