package com.jinxu.mes.dto;

import com.jinxu.mes.common.exception.ErrorMsg;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;

/**
 * 库存盘点单新增/更新请求 DTO（主子单：头 + 明细）
 */
@Data
public class StockCheckSaveDTO {

    /** 主键（为空=新增） */
    private Long id;

    /** 盘点单号（同租户唯一） */
    @NotBlank(message = ErrorMsg.BASIC_CODE_REQUIRED)
    private String checkNo;

    /** 仓库ID */
    @NotNull(message = ErrorMsg.STOCK_IN_WAREHOUSE_REQUIRED)
    private Long warehouseId;

    /** 盘点日期 */
    private LocalDate checkDate;

    /** 状态 1=草稿 2=已盘 */
    private Integer status;

    /** 盘点明细 */
    private List<StockCheckItemDTO> items;
}
