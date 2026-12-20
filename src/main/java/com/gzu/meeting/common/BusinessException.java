package com.gzu.meeting.common;

/** 业务异常：由全局异常处理器转换成统一 Result，code 表示业务状态码。 */
public class BusinessException extends RuntimeException {

    private final int code;

    public BusinessException(int code, String message) {
        super(message);
        this.code = code;
    }

    public BusinessException(String message) {
        this(400, message);
    }

    public int getCode() {
        return code;
    }
}
