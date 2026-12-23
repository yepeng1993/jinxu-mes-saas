package com.jinxu.mes.common.util;

import com.alibaba.excel.EasyExcel;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Excel 导出统一工具。
 * <p>
 * 收敛各控制器重复的「设置响应头 + 文件名编码 + EasyExcel 写出」样板代码，
 * 保证导出文件名、Content-Type、编码在所有接口一致。
 * </p>
 */
public final class ExcelUtils {

    private static final String CONTENT_TYPE =
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    private ExcelUtils() {
    }

    /**
     * 将数据以 Excel 二进制流写出到响应。
     *
     * @param response  HTTP 响应
     * @param fileName  文件名（不含扩展名的中文名，内部自动追加 .xlsx 并做 UTF-8 编码）
     * @param sheetName 工作表名
     * @param head      导出模型类型（带 @ExcelProperty 注解）
     * @param data      数据列表
     */
    public static void write(HttpServletResponse response, String fileName, String sheetName,
                             Class<?> head, List<?> data) throws IOException {
        String encodedName = URLEncoder.encode(fileName + ".xlsx", StandardCharsets.UTF_8);
        // 导出为二进制流，不能包装成 R<T>
        response.setContentType(CONTENT_TYPE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setHeader("Content-Disposition", "attachment;filename*=UTF-8''" + encodedName);
        EasyExcel.write(response.getOutputStream(), head)
                .sheet(sheetName)
                .doWrite(data);
    }
}
