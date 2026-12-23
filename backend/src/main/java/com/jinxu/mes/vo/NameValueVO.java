package com.jinxu.mes.vo;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.math.BigDecimal;

/** 通用「名称-数值」对（用于状态分布、TOP 排行等） */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class NameValueVO {

    /** 名称（状态文案 / 不良原因等） */
    private String name;

    /** 数值（数量 / 金额） */
    private BigDecimal value;
}
