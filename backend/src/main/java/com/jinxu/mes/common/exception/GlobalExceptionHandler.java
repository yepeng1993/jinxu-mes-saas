package com.jinxu.mes.common.exception;

import cn.dev33.satoken.exception.NotPermissionException;
import cn.dev33.satoken.exception.NotRoleException;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.jinxu.mes.common.result.R;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 全局异常处理
 * <p>统一返回 {@link R} 结构；面向用户的文案一律取自 {@link ErrorMsg}。
 * 校验类异常不回传原始内部细节，仅在服务端以 WARN 记录，并保留字段名等安全信息。</p>
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(BizException.class)
    public R<Void> handleBiz(BizException e) {
        log.warn("业务异常: {}", e.getMessage());
        return R.fail(e.getCode(), e.getMessage());
    }

    /**
     * 请求资源不存在 → 404
     */
    @ExceptionHandler(NoResourceFoundException.class)
    public R<Void> handleNotFound(NoResourceFoundException e) {
        log.warn("资源不存在: {}", e.getMessage());
        return R.fail(R.NOT_FOUND, ErrorMsg.RESOURCE_NOT_FOUND);
    }

    /**
     * 请求方法不支持 → 405
     */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public R<Void> handleMethodNotSupported(HttpRequestMethodNotSupportedException e) {
        log.warn("请求方法不支持: {}", e.getMessage());
        return R.fail(R.METHOD_NOT_ALLOWED, ErrorMsg.METHOD_NOT_ALLOWED);
    }

    /**
     * 越权访问（Sa-Token 权限 / 角色校验失败）→ HTTP 403
     */
    @ResponseStatus(HttpStatus.FORBIDDEN)
    @ExceptionHandler({NotPermissionException.class, NotRoleException.class})
    public R<Void> handleAccessDenied(Exception e) {
        log.warn("越权访问: {}", e.getMessage());
        return R.fail(R.FORBIDDEN, ErrorMsg.FORBIDDEN);
    }

    /**
     * 请求体参数校验失败 → 400（仅回传字段名，原始细节记入服务端日志）
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public R<Void> handleValid(MethodArgumentNotValidException e) {
        String fields = e.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getField)
                .distinct()
                .collect(Collectors.joining(", "));
        log.warn("参数校验失败, fields={}", fields, e);
        return R.fail(R.BAD_REQUEST, ErrorMsg.paramInvalid(fields));
    }

    /**
     * 参数绑定失败 → 400（仅回传字段名，原始细节记入服务端日志）
     */
    @ExceptionHandler(BindException.class)
    public R<Void> handleBind(BindException e) {
        String fields = e.getFieldErrors().stream()
                .map(FieldError::getField)
                .distinct()
                .collect(Collectors.joining(", "));
        log.warn("参数绑定失败, fields={}", fields, e);
        return R.fail(R.BAD_REQUEST, ErrorMsg.paramBindFailed(fields));
    }

    /**
     * 参数约束校验失败 → 400（仅回传约束位置，原始细节记入服务端日志）
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public R<Void> handleConstraint(ConstraintViolationException e) {
        String fields = e.getConstraintViolations().stream()
                .map(v -> v.getPropertyPath().toString())
                .distinct()
                .collect(Collectors.joining(", "));
        log.warn("参数约束失败, fields={}", fields, e);
        return R.fail(R.BAD_REQUEST, ErrorMsg.paramConstraintFailed(fields));
    }

    /**
     * 缺少必填请求参数 → 400（仅回传参数名）
     */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public R<Void> handleMissingParam(MissingServletRequestParameterException e) {
        log.warn("缺少请求参数: {}", e.getParameterName());
        return R.fail(R.BAD_REQUEST, ErrorMsg.paramError(e.getParameterName()));
    }

    /**
     * 请求体不可读（JSON 解析失败 / 类型不匹配）→ 400（仅回传字段路径，原始细节记入服务端日志）
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public R<Void> handleNotReadable(HttpMessageNotReadableException e) {
        log.warn("请求体解析失败", e);
        return R.fail(R.BAD_REQUEST, ErrorMsg.paramError(jsonFieldPath(e)));
    }

    /**
     * 路径/查询参数类型不匹配（如 ID 传入非数字）→ 400（仅回传参数名）
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public R<Void> handleTypeMismatch(MethodArgumentTypeMismatchException e) {
        log.warn("参数类型不匹配: name={}, value={}", e.getName(), e.getValue());
        return R.fail(R.BAD_REQUEST, ErrorMsg.paramError(e.getName()));
    }

    /**
     * 数据完整性约束冲突（重复键、外键缺失等）→ 400，避免直接暴露 500 系统错误。
     * 原始细节仅记入服务端日志，便于排查。
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public R<Void> handleDataIntegrity(DataIntegrityViolationException e) {
        log.warn("数据完整性约束冲突", e);
        return R.fail(R.BAD_REQUEST, ErrorMsg.DATA_CONSTRAINT_FAILED);
    }

    @ExceptionHandler(Exception.class)
    public R<Void> handleOther(Exception e) {
        log.error("系统异常", e);
        return R.fail(R.ERROR, ErrorMsg.SYSTEM_BUSY);
    }

    /**
     * 提取 JSON 解析失败时涉及的字段路径（仅字段名，属安全信息）
     *
     * @param e 请求体解析异常
     * @return 形如 {@code items.quantity} 的字段路径，取不到时返回空串
     */
    private String jsonFieldPath(HttpMessageNotReadableException e) {
        Throwable cause = e.getCause();
        if (cause instanceof JsonMappingException jme) {
            return jme.getPath().stream()
                    .map(JsonMappingException.Reference::getFieldName)
                    .filter(Objects::nonNull)
                    .collect(Collectors.joining("."));
        }
        return "";
    }
}
