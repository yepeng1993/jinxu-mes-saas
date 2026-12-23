package com.jinxu.mes.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.jinxu.mes.entity.ProcessRouteDO;
import com.jinxu.mes.entity.ProcessRouteItemDO;
import com.jinxu.mes.mapper.ProcessRouteItemMapper;
import com.jinxu.mes.mapper.ProcessRouteMapper;
import com.jinxu.mes.tenant.TenantContext;
import com.jinxu.mes.vo.ProcessRouteItemVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * 工艺路线服务
 * <p>按产品解析默认工艺路线并返回其工序明细，供工单/派工任务展开与前端展示复用。</p>
 */
@Service
@RequiredArgsConstructor
public class ProcessRouteService {

    private final ProcessRouteMapper processRouteMapper;
    private final ProcessRouteItemMapper processRouteItemMapper;

    /**
     * 查询指定产品的工艺路线工序明细。
     * <p>取该产品 is_default = true 的路线；无默认路线时取任意一条；均无则返回空列表。
     * 明细按 seq_no 升序。租户隔离。</p>
     *
     * @param productId 产品ID
     * @return 工序明细列表（无路线时为空列表，不抛异常）
     */
    public List<ProcessRouteItemDO> listRouteItemsByProduct(Long productId) {
        if (productId == null) {
            return new ArrayList<>();
        }
        Long tenantId = TenantContext.getTenantId();
        // 优先默认路线，其次任意一条
        ProcessRouteDO route = selectOneRoute(tenantId, productId, true);
        if (route == null) {
            route = selectOneRoute(tenantId, productId, false);
        }
        if (route == null) {
            return new ArrayList<>();
        }
        return processRouteItemMapper.selectList(new QueryWrapper<ProcessRouteItemDO>()
                .eq("route_id", route.getId())
                .orderByAsc("seq_no"));
    }

    /**
     * 面向接口的工序明细视图（前端展示工艺路线）。
     *
     * @param productId 产品ID
     * @return 明细 VO 列表（无路线时为空列表）
     */
    public List<ProcessRouteItemVO> listRouteItemVOsByProduct(Long productId) {
        List<ProcessRouteItemVO> vos = new ArrayList<>();
        for (ProcessRouteItemDO item : listRouteItemsByProduct(productId)) {
            vos.add(toItemVO(item));
        }
        return vos;
    }

    /**
     * 按产品取一条路线（defaultOnly=true 仅取默认路线），取 id 最小的一条。
     */
    private ProcessRouteDO selectOneRoute(Long tenantId, Long productId, boolean defaultOnly) {
        QueryWrapper<ProcessRouteDO> qw = new QueryWrapper<>();
        qw.eq("tenant_id", tenantId).eq("product_id", productId);
        if (defaultOnly) {
            qw.eq("is_default", true);
        }
        qw.orderByAsc("id").last("limit 1");
        return processRouteMapper.selectOne(qw);
    }

    /** 明细 DO → VO */
    private ProcessRouteItemVO toItemVO(ProcessRouteItemDO d) {
        ProcessRouteItemVO v = new ProcessRouteItemVO();
        v.setId(d.getId());
        v.setRouteId(d.getRouteId());
        v.setSeqNo(d.getSeqNo());
        v.setProcessId(d.getProcessId());
        v.setProcessNameSnapshot(d.getProcessNameSnapshot());
        v.setUnitPrice(d.getUnitPrice());
        v.setStandardTime(d.getStandardTime());
        v.setIsOutsource(d.getIsOutsource());
        v.setRemark(d.getRemark());
        return v;
    }
}
