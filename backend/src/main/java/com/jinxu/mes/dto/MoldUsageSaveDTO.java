package com.jinxu.mes.dto;

import com.jinxu.mes.common.exception.ErrorMsg;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 模具领用/归还新增/更新请求 DTO
 * check_in_at 为空表示尚未归还
 */
@Data
public class MoldUsageSaveDTO {

    /** 主键（为空=新增） */
    private Long id;

    /** 模具ID */
    @NotNull
    private Long moldId;

    /** 关联工单ID（可空） */
    private Long orderId;

    /** 领用人ID（可空） */
    private Long userId;

    /** 领用时间 */
    @NotNull
    private LocalDateTime checkOutAt;

    /** 归还时间（为空=未归还） */
    private LocalDateTime checkInAt;

    /** 归还时登记冲次增量（可选；填定时不小于 0） */
    @Min(value = 0, message = ErrorMsg.BASIC_STROKE_INVALID)
    private Long strokeAdded;

    /** 备注 */
    private String remark;
}
