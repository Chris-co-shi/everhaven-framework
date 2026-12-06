package com.everhaven.core.entity;

import java.util.Objects;

/**
 * 普通 HTTP JSON API 的统一响应信封。
 * <p>稳定机器码用于程序判断，展示消息不作为业务判断依据。HTTP 状态映射、
 * 序列化及协议适配由宿主负责；不应作为应用层领域用例返回值。</p>
 *
 * @param <T> 响应数据类型
 * @param code 非空稳定机器码
 * @param message 非空展示消息
 * @param data 响应数据，可以为 {@code null}
 */
public record Result<T>(String code, String message, T data) {

    /**
     * 成功响应的固定机器码。
     */
    public static final String SUCCESS_CODE = "success";
    /**
     * 成功响应的默认展示消息。
     */
    public static final String SUCCESS_MESSAGE = "success";

    /**
     * 构造响应并检查必填字段。
     *
     * @param code 稳定机器码
     * @param message 展示消息
     * @param data 可空响应数据
     * @throws NullPointerException 机器码或展示消息为 {@code null}
     */
    public Result {
        Objects.requireNonNull(code, "code must not be null");
        Objects.requireNonNull(message, "message must not be null");
    }

    /**
     * 创建携带数据的成功响应。
     *
     * @param <T> 响应数据类型
     * @param data 响应数据
     * @return 成功响应
     */
    public static <T> Result<T> success(T data) {
        return new Result<>(SUCCESS_CODE, SUCCESS_MESSAGE, data);
    }

    /**
     * 创建不携带数据的成功响应。
     *
     * @return 数据为 {@code null} 的成功响应
     */
    public static Result<Void> success() {
        return new Result<>(SUCCESS_CODE, SUCCESS_MESSAGE, null);
    }

    /**
     * 创建不携带数据的失败响应。
     *
     * @param <T> 响应数据类型
     * @param code 稳定失败码
     * @param message 展示消息
     * @return 失败响应
     * @throws NullPointerException 机器码或消息为 {@code null}
     */
    public static <T> Result<T> failure(String code, String message) {
        return new Result<>(code, message, null);
    }

    /**
     * 创建携带附加数据的失败响应。
     *
     * @param <T> 响应数据类型
     * @param code 稳定失败码
     * @param message 展示消息
     * @param data 附加数据
     * @return 失败响应
     * @throws NullPointerException 机器码或消息为 {@code null}
     */
    public static <T> Result<T> failure(String code, String message, T data) {
        return new Result<>(code, message, data);
    }
}
