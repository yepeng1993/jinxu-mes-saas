package com.jinxu.mes.agent.spi;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 能力产物文件元数据。
 *
 * <p>产物以文件形式落地（SVG 方案图、PDF 报价单等），由 {@code url}/{@code previewUrl}
 * 指向可访问地址，避免大对象进响应体。</p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Artifact implements Serializable {

    /** 文件名 */
    private String name;

    /** 文件类型：SVG / PDF / JSON / DXF 等 */
    private String type;

    /** 访问地址 */
    private String url;

    /** 预览地址（前端图片/iframe 直接预览，可能指向 {@link #url}） */
    private String previewUrl;

    /** 文件大小（字节，未知为 0） */
    private long size;
}
