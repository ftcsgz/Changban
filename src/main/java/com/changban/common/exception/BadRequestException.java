package com.changban.common.exception;

/** 请求参数或当前业务状态不合法。 */
public class BadRequestException extends RuntimeException {
    public BadRequestException(String message) {
        super(message);
    }
}
