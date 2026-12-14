package com.hjyp.onetable.common.result;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 全局业务状态码。
 * <p>
 * 业务特有的错误码建议单独维护（如 OrderErrorCode），不要把所有码都堆在这里。
 */
@Getter
@AllArgsConstructor
public enum ResultCode {

    SUCCESS(200, "操作成功"),
    PARAM_ERROR(400, "参数错误"),
    UNAUTHORIZED(401, "未登录或登录已过期"),
    FORBIDDEN(403, "无权限访问"),
    NOT_FOUND(404, "资源不存在"),
    METHOD_NOT_ALLOWED(405, "请求方式不支持"),
    TOO_MANY_REQUESTS(429, "请求过于频繁，请稍后再试"),
    FAIL(500, "操作失败"),
    SERVICE_UNAVAILABLE(503, "服务暂不可用");

    private final int code;
    private final String msg;
}
