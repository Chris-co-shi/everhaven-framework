package com.everhaven.i18n.runtime;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.*;

/**
 * 验证固定基础语言的规范化、非法请求回退与管理写入语言校验。
 */
class LocalBaseLocalePolicyTest {
    private final LocalBaseLocalePolicy policy = new LocalBaseLocalePolicy("zh-cn");

    @Test
    void normalizesBaseAndRequestedLocale() {
        assertThat(policy.baseLocale()).isEqualTo("zh-CN");
        assertThat(policy.requireLocale("EN-us")).isEqualTo("en-US");
        assertThat(policy.effectiveLocale("zh-hant-tw")).isEqualTo("zh-Hant-TW");
    }

    @Test
    void acceptsValidLocaleWithoutRemoteSupportedLocaleList() {
        assertThat(policy.effectiveLocale("de-DE")).isEqualTo("de-DE");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "en_US", "und", "!"})
    void invalidRequestFallsBackButInvalidWriteIsRejected(String locale) {
        assertThat(policy.effectiveLocale(locale)).isEqualTo("zh-CN");
        assertThatIllegalArgumentException().isThrownBy(() -> policy.requireLocale(locale));
    }

    @Test
    void invalidBaseLocaleFailsAtConstruction() {
        assertThatIllegalArgumentException().isThrownBy(() -> new LocalBaseLocalePolicy("en_US"));
    }
}
