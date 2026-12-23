package com.jinxu.mes.dto;

import com.jinxu.mes.common.exception.ErrorMsg;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;

/** 新建领料出库单请求 DTO */
@Data
public class StockOutCreateDTO {
    private String docNo;
    private String docType;
    private String refOrderNo;
    @NotNull(message = ErrorMsg.STOCK_OUT_WAREHOUSE_REQUIRED)
    private Long warehouseId;
    /** 出库日期 */
    private LocalDate outDate;
    private String remark;
    @NotEmpty(message = ErrorMsg.STOCK_OUT_ITEM_EMPTY)
    @Valid
    private List<StockOutItemDTO> items;

    /** 客户端请求号（幂等键）：离线补传 / 网络重试时保持不变，服务端保证只生成一张单据 */
    private String requestId;
}
