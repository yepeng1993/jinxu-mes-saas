package com.jinxu.mes.dto;

import com.jinxu.mes.common.exception.ErrorMsg;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

/**
 * PDA 扫码报工请求 DTO
 * <p>扫码报工（/pda/report）需携带 code；任务完工（/pda/task/{id}/finish）时 code 可为空。</p>
 */
@Data
public class PdaReportDTO {

    /** 扫码内容（可为空：完工接口用 taskId 定位工单） */
    private String code;

    /** 合格/完工数量 */
    @NotNull(message = ErrorMsg.QUALIFIED_QTY_INVALID)
    private BigDecimal finishQty;

    /** 不良数量 */
    private BigDecimal defectQty;

    /** 派工任务ID（扫码报工可选：绑定任务以支撑工时 / 计件） */
    private Long taskId;

    /** 返工数量 */
    private BigDecimal reworkQty;

    /** 实际工时（小时） */
    private BigDecimal workHours;

    /** 设备ID（设备台账上线后改为必选；当前仅透传，暂不落库） */
    private Long machineId;

    /** 不良原因ID（不良数量 > 0 时必填） */
    private Long defectReasonId;

    /** 不良描述 */
    private String defectDesc;

    /** 客户端请求号（幂等键）：离线补传 / 网络重试时保持不变，服务端保证只入账一次 */
    private String requestId;
}
