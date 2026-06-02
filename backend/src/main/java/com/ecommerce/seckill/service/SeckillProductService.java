package com.ecommerce.seckill.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.ecommerce.common.exception.BizException;
import com.ecommerce.seckill.dto.SeckillProductRequest;
import com.ecommerce.seckill.entity.SeckillProduct;
import com.ecommerce.seckill.mapper.SeckillProductMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class SeckillProductService {

    private final SeckillProductMapper seckillProductMapper;

    public List<SeckillProduct> listAll() {
        return seckillProductMapper.selectList(
                new LambdaQueryWrapper<SeckillProduct>()
                        .orderByDesc(SeckillProduct::getCreateTime)
        );
    }

    public List<SeckillProduct> listActive() {
        return seckillProductMapper.selectList(
                new LambdaQueryWrapper<SeckillProduct>()
                        .eq(SeckillProduct::getStatus, 1)
                        .orderByDesc(SeckillProduct::getCreateTime)
        );
    }

    public SeckillProduct getById(Long id) {
        SeckillProduct sp = seckillProductMapper.selectById(id);
        if (sp == null) throw new BizException(404, "秒杀商品不存在");
        return sp;
    }

    public Long create(SeckillProductRequest req) {
        if (req.getStartTime().isAfter(req.getEndTime())) {
            throw new BizException(400, "开始时间不能晚于结束时间");
        }
        SeckillProduct sp = new SeckillProduct();
        sp.setProductId(req.getProductId());
        sp.setSkuId(req.getSkuId());
        sp.setSeckillPrice(req.getSeckillPrice());
        sp.setTotalStock(req.getTotalStock());
        sp.setAvailableStock(req.getTotalStock());
        sp.setStartTime(req.getStartTime());
        sp.setEndTime(req.getEndTime());
        sp.setStatus(1);
        seckillProductMapper.insert(sp);
        return sp.getId();
    }

    public void update(Long id, SeckillProductRequest req) {
        SeckillProduct sp = getById(id);
        if (req.getProductId() != null) sp.setProductId(req.getProductId());
        if (req.getSkuId() != null) sp.setSkuId(req.getSkuId());
        if (req.getSeckillPrice() != null) sp.setSeckillPrice(req.getSeckillPrice());
        if (req.getTotalStock() != null) sp.setTotalStock(req.getTotalStock());
        if (req.getStartTime() != null) sp.setStartTime(req.getStartTime());
        if (req.getEndTime() != null) sp.setEndTime(req.getEndTime());
        seckillProductMapper.updateById(sp);
    }

    public void delete(Long id) {
        getById(id);
        seckillProductMapper.deleteById(id);
    }

    public void updateStatus(Long id, Integer status) {
        SeckillProduct sp = getById(id);
        sp.setStatus(status);
        seckillProductMapper.updateById(sp);
    }

    public void decrementAvailableStock(Long seckillProductId) {
        seckillProductMapper.update(null,
                new LambdaUpdateWrapper<SeckillProduct>()
                        .eq(SeckillProduct::getId, seckillProductId)
                        .gt(SeckillProduct::getAvailableStock, 0)
                        .setSql("available_stock = available_stock - 1")
        );
    }

    public void incrementAvailableStock(Long seckillProductId) {
        seckillProductMapper.update(null,
                new LambdaUpdateWrapper<SeckillProduct>()
                        .eq(SeckillProduct::getId, seckillProductId)
                        .setSql("available_stock = available_stock + 1")
        );
    }
}
