package com.jinxu.mes.vo;

import lombok.Data;

import java.util.Map;

/**
 * PDA 扫码解析结果 VO
 * <p>codeType 取值：ORDER / MATERIAL / LOCATION / WAREHOUSE</p>
 */
@Data
public class PdaResolveVO {

    /** 条码类型：ORDER / MATERIAL / LOCATION / WAREHOUSE */
    private String codeType;

    /** 业务主键 */
    private Long bizId;

    /** 业务编码 */
    private String bizNo;

    /** 业务名称 */
    private String bizName;

    /** 附加信息（按类型不同携带不同字段） */
    private Map<String, Object> extra;
}
