package com.jinxu.mes.vo;

import lombok.Data;

import java.math.BigDecimal;

/** 按日趋势点（单值） */
@Data
public class DailyPointVO {

    /** 日期（MM-dd） */
    private String date;

    /** 数值（如完工产量） */
    private BigDecimal value;
}
