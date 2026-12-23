package com.jinxu.mes.dto;

import com.jinxu.mes.common.exception.ErrorMsg;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 送货单新增/更新请求 DTO（单据头 + 明细行）
 */
@Data
public class DeliveryNoteSaveDTO {

    /** 主键（为空=新增） */
    private Long id;

    /** 送货单号（前端生成默认值，后端校验同租户唯一） */
    @NotBlank(message = ErrorMsg.BASIC_CODE_REQUIRED)
    private String noteNo;

    /** 关联销售订单（可空） */
    private Long salesOrderId;

    /** 客户ID */
    private Long customerId;

    /** 送货日期 */
    private LocalDate deliveryDate;

    /** 签收人 */
    private String signedBy;

    /** 签收时间 */
    private LocalDateTime signedAt;

    /** 状态：1 草稿 / 2 已发货 / 3 已签收 */
    private Integer status;

    /** 备注 */
    private String remark;

    /** 送货明细 */
    @NotEmpty(message = ErrorMsg.STOCK_IN_ITEM_EMPTY)
    @Valid
    private List<DeliveryNoteItemDTO> items;
}
