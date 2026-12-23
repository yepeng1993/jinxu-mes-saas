package com.jinxu.mes.common.result;

import com.jinxu.mes.common.exception.ErrorMsg;
import lombok.Data;

import java.io.Serializable;

/**
 * 统一返回结果
 * 前后端契约：所有 API 都返回此结构
 */
@Data
public class R<T> implements Serializable {

    public static final int OK = 200;
    public static final int ERROR = 500;
    public static final int UNAUTH = 401;
    public static final int FORBIDDEN = 403;
    public static final int NOT_FOUND = 404;
    public static final int METHOD_NOT_ALLOWED = 405;
    public static final int BAD_REQUEST = 400;
    public static final int TOO_MANY_REQUESTS = 429;

    private int code;
    private String msg;
    private T data;
    private Long timestamp;

    public R() {
        this.timestamp = System.currentTimeMillis();
    }

    public R(int code, String msg, T data) {
        this.code = code;
        this.msg = msg;
        this.data = data;
        this.timestamp = System.currentTimeMillis();
    }

    public static <T> R<T> ok() {
        return new R<>(OK, "success", null);
    }

    public static <T> R<T> ok(T data) {
        return new R<>(OK, "success", data);
    }

    public static <T> R<T> ok(String msg, T data) {
        return new R<>(OK, msg, data);
    }

    public static <T> R<T> fail(String msg) {
        return new R<>(ERROR, msg, null);
    }

    public static <T> R<T> fail(int code, String msg) {
        return new R<>(code, msg, null);
    }

    public static <T> R<T> unauth() {
        return new R<>(UNAUTH, ErrorMsg.UNAUTHORIZED, null);
    }

    public static <T> R<T> forbidden() {
        return new R<>(FORBIDDEN, ErrorMsg.FORBIDDEN, null);
    }

    /** 请求过于频繁（限流） */
    public static <T> R<T> tooManyRequests(String msg) {
        return new R<>(TOO_MANY_REQUESTS, msg, null);
    }
}
