package com.jinxu.mes.dto;

import com.jinxu.mes.common.exception.ErrorMsg;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

import java.math.BigDecimal;

/**
 * PDA 扫码出入库请求 DTO
 * <p>扫码入库/领料出库共用：物料编码 + 仓库编码定位业务对象，复用 StockInService / StockOutService。</p>
 */
@Data
public class PdaStockDTO {

    /** 物料编码 */
    @NotBlank(message = ErrorMsg.PDA_CODE_REQUIRED)
    private String materialCode;

    /** 仓库编码 */
    @NotBlank(message = ErrorMsg.PDA_CODE_REQUIRED)
    private String warehouseCode;

    /** 库位编码（可选） */
    private String locCode;

    /** 数量 */
    @NotNull(message = ErrorMsg.PDA_QTY_POSITIVE)
    @Positive(message = ErrorMsg.PDA_QTY_POSITIVE)
    private BigDecimal quantity;

    /** 批次号（可选） */
    private String batchNo;

    /** 客户端请求号（幂等键）：离线补传 / 网络重试时保持不变，服务端保证只入账一次 */
    private String requestId;
}
