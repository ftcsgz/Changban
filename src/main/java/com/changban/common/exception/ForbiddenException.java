package com.changban.common.exception;

/** 当前认证用户没有执行该操作的权限。 */
public class ForbiddenException extends RuntimeException {
    public ForbiddenException(String message) {
        super(message);
    }
}
