package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 字典 */
@Data @EqualsAndHashCode(callSuper = true) @TableName("t_dict")
public class DictDO extends BaseDO {
    private String dictCode;
    private String dictName;
    private String itemCode;
    private String itemName;
}
