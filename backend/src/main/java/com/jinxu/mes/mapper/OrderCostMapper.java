package com.jinxu.mes.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.jinxu.mes.entity.OrderCostDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * ★ 工单成本 Mapper
 */
@Mapper
public interface OrderCostMapper extends BaseMapper<OrderCostDO> {

    /**
     * 按工单汇总外协分摊金额
     */
    @Select("SELECT order_id, COALESCE(SUM(amount),0) as total " +
            "FROM t_outsourcing_fee_allocation " +
            "WHERE tenant_id = #{tenantId} GROUP BY order_id")
    List<Map<String, Object>> sumOutsourceByOrder(@Param("tenantId") Long tenantId);

    /**
     * 按工单汇总人工成本（报工数量 * 工序单价）
     */
    @Select("SELECT r.order_id, COALESCE(SUM(r.finish_qty * COALESCE(p.unit_price,0)),0) as total " +
            "FROM t_order_report r LEFT JOIN t_process p ON r.task_id = p.id " +
            "WHERE r.tenant_id = #{tenantId} GROUP BY r.order_id")
    List<Map<String, Object>> sumLaborByOrder(@Param("tenantId") Long tenantId);

    /**
     * 毛利报表查询（关联工单，带出 orderNo / productName）
     * <p>注意：t_order_cost 无 is_deleted 列，仅 t_production_order 有。</p>
     * <p>keywordLike 由 Service 侧预先拼成 {@code %kw%}：JDBC URL 带 stringtype=unspecified 时
     * pgjdbc 以「未指定类型」下发字符串参数，SQL 里 CONCAT('%', ?, '%') 会让 PG 无法推断参数类型
     * （报 could not determine data type of parameter），故直接走 LIKE 绑定。</p>
     */
    @Select("<script>" +
            "SELECT oc.*, po.order_no AS order_no, po.product_name_snapshot AS product_name " +
            "FROM t_order_cost oc " +
            "JOIN t_production_order po ON po.id = oc.order_id " +
            "WHERE oc.tenant_id = #{tenantId} AND po.is_deleted = FALSE " +
            "<if test='productId != null'> AND po.product_id = #{productId}</if>" +
            "<if test='status != null'> AND po.status = #{status}</if>" +
            "<if test='startDate != null'> AND po.created_at &gt;= #{startDate}</if>" +
            "<if test='endDate != null'> AND po.created_at &lt;= #{endDate}</if>" +
            "<if test=\"keywordLike != null and keywordLike != ''\"> AND (po.order_no LIKE #{keywordLike} " +
            "OR po.product_name_snapshot LIKE #{keywordLike})</if>" +
            " ORDER BY po.order_no DESC" +
            "</script>")
    List<OrderCostDO> selectGrossProfitReport(
            @Param("tenantId") Long tenantId,
            @Param("productId") Long productId,
            @Param("status") Integer status,
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate,
            @Param("keywordLike") String keywordLike
    );

    /**
     * 按工单汇总制造费用分摊
     */
    @Select("SELECT order_id, COALESCE(SUM(amount),0) as total " +
            "FROM t_mfg_overhead_alloc WHERE tenant_id = #{tenantId} GROUP BY order_id")
    List<Map<String, Object>> sumOverheadByOrder(@Param("tenantId") Long tenantId);
}
