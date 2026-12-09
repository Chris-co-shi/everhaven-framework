package com.everhaven.core.error;

/**
 * 表示分页请求的页码、每页条数或查询偏移量超出允许范围。
 */
public final class InvalidPageQueryException extends IllegalArgumentException {

    public InvalidPageQueryException(String message) {
        super(message);
    }
}
