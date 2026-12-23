package com.jinxu.mes.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 余料优先选料（智能选料）响应 VO
 *
 * <p>每条记录代表一块可容纳目标零件的可用余料，含最大可切件数与利用率，
 * 由服务端按「够用且最小」优先排序后返回。</p>
 */
@Data
public class RemnantMatchVO {

    /** 余料ID */
    private Long remnantId;

    /** 余料编号 */
    private String remnantNo;

    /** 原板材物料ID */
    private Long materialId;

    /** 物料编码（展示） */
    private String materialCode;

    /** 物料名称（展示） */
    private String materialName;

    /** 材质快照 */
    private String materialGrade;

    /** 厚度快照 mm */
    private BigDecimal thicknessMm;

    /** 余料剩余幅宽 mm */
    private BigDecimal widthMm;

    /** 余料剩余长度 mm */
    private BigDecimal lengthMm;

    /** 估算重量 kg */
    private BigDecimal weightKg;

    /** 仓库ID（领用时作为出库仓库） */
    private Long warehouseId;

    /** 仓库名称（展示） */
    private String warehouseName;

    /** 该余料最多可切零件数（按最优排布方向取较大值） */
    private Integer fitQty;

    /** 是否需旋转 90° 才能放下（无法正向放下时为 true） */
    private Boolean needRotate;

    /** 面积利用率（百分比，保留 2 位小数） */
    private BigDecimal utilization;
}
