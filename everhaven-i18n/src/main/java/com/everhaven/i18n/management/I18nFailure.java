package com.everhaven.i18n.management;

import java.util.Objects;

/**
 * Framework 公共 I18n 用例的稳定失败语义。
 *
 * <p>仅携带稳定业务失败类别及 code，不绑定 HTTP 或持久化技术。
 * 基础设施异常不被此类型吞掉，继续由宿主错误边界按依赖故障处理。</p>
 */
public final class I18nFailure extends RuntimeException {
    /** 管理用例可预期的失败类别。 */
    public enum Kind { NOT_FOUND, CONFLICT }

    private final Kind kind;
    private final String code;

    /** @param kind 业务失败类别 @param code 对外稳定错误码 */
    public I18nFailure(Kind kind, String code) {
        this(kind, code, null);
    }

    /** 保留底层明确的条件写入拒绝作为诊断原因。 */
    public I18nFailure(Kind kind, String code, Throwable cause) {
        super(Objects.requireNonNull(code, "code 不能为空"), cause);
        this.kind = Objects.requireNonNull(kind, "kind 不能为空");
        if (code.isBlank()) throw new IllegalArgumentException("code 不能为空白");
        this.code = code;
    }

    /** @return 失败类别 */
    public Kind kind() {
        return kind;
    }

    /** @return 对外稳定错误码 */
    public String code() {
        return code;
    }
}
