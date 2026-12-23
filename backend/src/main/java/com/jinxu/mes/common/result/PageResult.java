package com.jinxu.mes.common.result;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 分页结果（统一分页返回结构，前后端契约）
 */
@Data
public class PageResult<T> implements Serializable {

    private List<T> records;
    private long total;
    private long page;
    private long pageSize;

    public PageResult() {}

    public PageResult(List<T> records, long total, long page, long pageSize) {
        this.records = records;
        this.total = total;
        this.page = page;
        this.pageSize = pageSize;
    }

    public static <T> PageResult<T> of(List<T> records, long total, long page, long pageSize) {
        return new PageResult<>(records, total, page, pageSize);
    }

    public static <T> R<PageResult<T>> ok(List<T> records, long total, long page, long pageSize) {
        return R.ok(new PageResult<>(records, total, page, pageSize));
    }
}
