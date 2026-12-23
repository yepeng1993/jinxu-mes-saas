package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 模具档案
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_mold")
public class MoldDO extends BaseDO {

    /** 模具编号 */
    private String moldCode;

    /** 模具名称 */
    private String moldName;

    /** 适用产品 */
    private Long productId;

    /** 类型 */
    private String type;

    /** 预警冲次 */
    private Long warningStroke;

    /** 最大冲次 */
    private Long maxStroke;

    /** 累计冲次 */
    private Long currentStroke;

    /** 状态 1正常 2维修中 3停用 4报废 */
    private Integer status;

    /** 存放位置 */
    private String location;

    /** 采购日期 */
    private LocalDate purchaseDate;

    private String remark;
}
