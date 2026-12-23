package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 单据编号规则（t_doc_no_rule）
 * 注意：该表无 created_at / updated_at / is_deleted，故不继承 BaseDO
 */
@Data
@TableName("t_doc_no_rule")
public class DocNoRuleDO {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    /** 单据类型 SO/PO/MO/DO/IO/OO/RO/QC... */
    private String docType;

    /** 前缀 */
    private String prefix;

    /** 日期格式，如 yyyyMMdd */
    private String datePattern;

    /** 流水号长度 */
    private Integer seqLength;

    /** 当前流水值 */
    private Long currentSeq;
}
