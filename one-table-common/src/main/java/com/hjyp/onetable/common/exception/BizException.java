package com.hjyp.onetable.common.exception;

import com.hjyp.onetable.common.result.ResultCode;
import lombok.Getter;

/**
 * 业务异常。
 * <p>
 * 由 {@code GlobalExceptionHandler} 统一捕获并转换为 {@code Result}。
 * 业务代码里"可预期的失败"抛这个，不要抛 RuntimeException。
 */
@Getter
public class BizException extends RuntimeException {

    private final int code;

    public BizException(String message) {
        super(message);
        this.code = ResultCode.FAIL.getCode();
    }

    public BizException(ResultCode resultCode) {
        super(resultCode.getMsg());
        this.code = resultCode.getCode();
    }

    public BizException(int code, String message) {
        super(message);
        this.code = code;
    }

    /** 条件成立时抛出业务异常，省掉 if 大括号 */
    public static void throwIf(boolean condition, String message) {
        if (condition) {
            throw new BizException(message);
        }
    }
}
