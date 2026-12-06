package com.everhaven.i18n.store;

import java.util.Objects;

/**
 * 存储端可预期的条件写入拒绝，不是访问故障或管理用例的对外错误码。
 * 底层访问故障不得转换为此类型；可保留导致明确拒绝的原始异常。
 */
public final class I18nStoreWriteException extends RuntimeException {
    public enum Reason {
        DUPLICATE_KEY,
        NOT_FOUND,
        VERSION_CONFLICT,
        VERSION_EXHAUSTED
    }

    private final Reason reason;

    public I18nStoreWriteException(Reason reason) {
        this(reason, null);
    }

    public I18nStoreWriteException(Reason reason, Throwable cause) {
        super(Objects.requireNonNull(reason, "reason 不能为空").name(), cause);
        this.reason = reason;
    }

    public Reason reason() {
        return reason;
    }
}
