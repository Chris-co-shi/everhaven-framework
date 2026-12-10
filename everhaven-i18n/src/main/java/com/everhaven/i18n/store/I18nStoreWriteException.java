package com.everhaven.i18n.store;

import java.util.Objects;

/**
 * 存储端可预期的条件写入拒绝，不是访问故障或管理用例的对外错误码。
 * 底层访问故障不得转换为此类型；可保留导致明确拒绝的原始异常。
 */
public final class I18nStoreWriteException extends RuntimeException {
    /**
     * 存储条件写入被明确拒绝的原因。
     */
    public enum Reason {
        /**
         * 消息键已存在。
         */
        DUPLICATE_KEY,
        /**
         * 待更新聚合不存在。
         */
        NOT_FOUND,
        /**
         * 预期版本与当前版本不匹配。
         */
        VERSION_CONFLICT,
        /**
         * 版本已无法继续推进。
         */
        VERSION_EXHAUSTED
    }

    private final Reason reason;

    /**
     * 构造不带底层原因的条件写入拒绝。
     *
     * @param reason 拒绝原因
     * @throws NullPointerException 原因为空引用
     */
    public I18nStoreWriteException(Reason reason) {
        this(reason, null);
    }

    /**
     * 构造条件写入拒绝并保留诊断原因。
     *
     * @param reason 拒绝原因
     * @param cause 可空底层异常
     * @throws NullPointerException 原因为空引用
     */
    public I18nStoreWriteException(Reason reason, Throwable cause) {
        super(Objects.requireNonNull(reason, "reason 不能为空").name(), cause);
        this.reason = reason;
    }

    /**
     * 获取条件写入拒绝原因。
     *
     * @return 拒绝原因
     */
    public Reason reason() {
        return reason;
    }
}
