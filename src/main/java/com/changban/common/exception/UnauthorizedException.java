package com.changban.common.exception;

/** 当前请求没有可用的认证主体。 */
public class UnauthorizedException extends RuntimeException {
    public UnauthorizedException(String message) {
        super(message);
    }
}
