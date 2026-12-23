package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 不良记录 */
@Data @EqualsAndHashCode(callSuper = true) @TableName("t_defect_record")
public class DefectRecordDO extends BaseDO {
    private Long qcOrderId;
    private Long orderId;
    private Long defectReasonId;
    private String defectDesc;
    private java.math.BigDecimal defectQty;
    private String imageUrls;
    private Long reporterId;
    private java.time.LocalDateTime reportTime;
    private String batchNo;
    private String snCode;
}
