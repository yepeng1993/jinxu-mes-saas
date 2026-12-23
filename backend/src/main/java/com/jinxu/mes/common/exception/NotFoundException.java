package com.jinxu.mes.common.exception;

/**
 * 资源不存在异常。
 * <p>语义上对应 HTTP 404，与普通业务错误（500）区分：当按主键/编码查无记录时抛出，
 * 由全局异常处理器统一映射为业务码 404，避免资源不存在被误报为系统错误。</p>
 */
public class NotFoundException extends BizException {

    public NotFoundException(String msg) {
        super(404, msg);
    }
}
