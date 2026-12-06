package com.everhaven.i18n.management;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;

/**
 * 验证业务失败类别、稳定错误码及底层诊断原因的保留。
 */
class I18nFailureTest {
    @Test
    void preservesStableFailureKindAndCode() {
        var failure = new I18nFailure(I18nFailure.Kind.CONFLICT, "framework.i18n.stale_version");

        assertThat(failure.kind()).isEqualTo(I18nFailure.Kind.CONFLICT);
        assertThat(failure.code()).isEqualTo("framework.i18n.stale_version");
        assertThat(failure).hasMessage("framework.i18n.stale_version");
    }

    @Test
    void preservesUnderlyingRejectionAndRejectsInvalidMetadata() {
        var cause = new IllegalStateException("conflict");
        assertThat(new I18nFailure(I18nFailure.Kind.CONFLICT, "framework.i18n.stale_version", cause))
                .hasCause(cause);
        assertThatNullPointerException().isThrownBy(() -> new I18nFailure(null, "code"));
        assertThatIllegalArgumentException().isThrownBy(() -> new I18nFailure(I18nFailure.Kind.CONFLICT, " "));
    }
}
