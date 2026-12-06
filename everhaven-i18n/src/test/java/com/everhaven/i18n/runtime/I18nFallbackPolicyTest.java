package com.everhaven.i18n.runtime;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.*;

class I18nFallbackPolicyTest {
    private final LocalBaseLocalePolicy policy = new LocalBaseLocalePolicy("zh-CN");

    @Test
    void ordersExactScriptLanguageAndBaseWithoutDuplicates() {
        var selection = I18nFallbackPolicy.select(policy, "zh-Hant-TW");
        assertThat(selection.effectiveLocale()).isEqualTo("zh-Hant-TW");
        assertThat(selection.candidates()).containsExactly("zh-Hant-TW", "zh-Hant", "zh", "zh-CN");
        assertThat(I18nFallbackPolicy.select(policy, "en-GB").candidates())
                .containsExactly("en-GB", "en", "zh-CN", "zh");
    }

    @Test
    void usesBaseForInvalidOrAbsentRequest() {
        assertThat(I18nFallbackPolicy.select(policy, null).candidates()).containsExactly("zh-CN", "zh");
        assertThat(I18nFallbackPolicy.select(policy, "en_US").effectiveLocale()).isEqualTo("zh-CN");
    }

    @Test
    void choosesFirstAvailableCandidateRegardlessOfStorageOrder() {
        var selection = I18nFallbackPolicy.select(policy, "en-GB");
        var texts = Map.of("zh-CN", "基础", "en", "English");
        assertThat(selection.findText(texts::get)).contains("English");
        assertThat(selection.findText(candidate -> null)).isEmpty();
    }

    @Test
    void invalidatesDescendantsAndBaseAncestorsConservatively() {
        assertThat(I18nFallbackPolicy.affectsAllLocales("en", "zh-CN")).isTrue();
        assertThat(I18nFallbackPolicy.affectsAllLocales("zh-Hant", "zh-CN")).isTrue();
        assertThat(I18nFallbackPolicy.affectsAllLocales("zh", "zh-CN")).isTrue();
        assertThat(I18nFallbackPolicy.affectsAllLocales("zh-CN", "zh-CN")).isTrue();
        assertThat(I18nFallbackPolicy.affectsAllLocales("en-US", "zh-CN")).isFalse();
        assertThat(I18nFallbackPolicy.affectsAllLocales("zh-Hant-TW", "zh-CN")).isFalse();
    }

    @Test
    void rejectsInvalidOrNonCanonicalPolicyOutput() {
        var invalid = new I18nLocalePolicy() {
            public String requireLocale(String locale) { return locale; }
            public String effectiveLocale(String locale) { return "en-us"; }
            public String baseLocale() { return "zh-CN"; }
        };
        assertThatIllegalStateException().isThrownBy(() -> I18nFallbackPolicy.select(invalid, "en-US"))
                .withMessageContaining("effectiveLocale");
        assertThatIllegalStateException().isThrownBy(() -> I18nFallbackPolicy.checkedLocale("baseLocale", null));
    }
}
