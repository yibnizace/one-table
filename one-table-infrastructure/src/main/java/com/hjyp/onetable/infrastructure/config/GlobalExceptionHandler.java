package com.hjyp.onetable.infrastructure.config;

import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.exception.NotPermissionException;
import cn.dev33.satoken.exception.NotRoleException;
import com.hjyp.onetable.common.exception.BizException;
import com.hjyp.onetable.common.result.Result;
import com.hjyp.onetable.common.result.ResultCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.BindException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * 全局异常处理：所有异常统一转换成 {@link Result}，前端只处理一种响应结构。
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * Sa-Token 鉴权异常
     */
    @ExceptionHandler(NotLoginException.class)
    public Result<Void> handleNotLogin(NotLoginException e) {
        log.warn("未登录拦截: {}", e.getMessage());
        return Result.error(ResultCode.UNAUTHORIZED);
    }

    @ExceptionHandler({NotRoleException.class, NotPermissionException.class})
    public Result<Void> handleForbidden(RuntimeException e) {
        log.warn("权限不足拦截: {}", e.getMessage());
        return Result.error(ResultCode.FORBIDDEN);
    }

    /**
     * 参数校验异常
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public Result<Void> handleValidation(MethodArgumentNotValidException e) {
        String msg = e.getBindingResult().getFieldErrors().stream()
                .map(f -> f.getField() + ": " + f.getDefaultMessage())
                .reduce((a, b) -> a + "; " + b)
                .orElse("参数校验失败");
        log.warn("参数校验失败: {}", msg);
        return Result.error(ResultCode.PARAM_ERROR.getCode(), msg);
    }

    @ExceptionHandler(BindException.class)
    public Result<Void> handleBind(BindException e) {
        String msg = e.getFieldErrors().stream()
                .map(f -> f.getField() + ": " + f.getDefaultMessage())
                .reduce((a, b) -> a + "; " + b)
                .orElse("参数绑定失败");
        log.warn("参数绑定失败: {}", msg);
        return Result.error(ResultCode.PARAM_ERROR.getCode(), msg);
    }

    // ==================== 文件上传 ====================

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public Result<Void> handleMaxUploadSize(MaxUploadSizeExceededException e) {
        log.warn("文件过大: {}", e.getMessage());
        return Result.error(ResultCode.PARAM_ERROR.getCode(), "文件大小超出限制");
    }

    // ==================== 业务异常 ====================

    @ExceptionHandler(BizException.class)
    public Result<Void> handleBusiness(BizException e) {
        log.warn("业务异常: {}", e.getMessage());
        return Result.error(e.getCode(), e.getMessage());
    }

    // ==================== 静态资源不存在（如扫描器探测的 /.env、/wp-admin 等） ====================

    /**
     * 处理静态资源兜底映射 {@code /**} 未命中文件时抛出的异常。
     *
     * <p>这不是"程序出错"，而是 Spring 6 用来表达"这个路径没有对应资源"的标准方式。
     * 触发者通常是浏览器（favicon 已由 FaviconController 接走）、搜索引擎爬虫、
     * 安全扫描软件，以及开发时手误写错的接口路径。
     *
     * <p>因此这里只记 trace 级别：默认配置下不输出，需要排查路由问题时
     * 把 {@code com.hjyp.onetable} 的日志级别调到 trace 即可看到。
     * 响应体仍统一返回 {@link ResultCode#NOT_FOUND}，前端拿到的结构与其它错误一致。
     */
    @ExceptionHandler(NoResourceFoundException.class)
    public Result<Void> handleNoResourceFound(NoResourceFoundException e) {
        log.trace("资源不存在: /{}", e.getResourcePath());
        return Result.error(ResultCode.NOT_FOUND);
    }

    // ==================== 兜底：未知异常 ====================

    @ExceptionHandler(Exception.class)
    public Result<Void> handleException(Exception e) {
        log.error("未知异常", e);
        return Result.error(ResultCode.FAIL.getCode(), "系统繁忙，请稍后重试");
    }
}
