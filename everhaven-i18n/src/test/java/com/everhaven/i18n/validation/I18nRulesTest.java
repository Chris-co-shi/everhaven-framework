package com.everhaven.i18n.validation;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.*;

/**
 * 验证公共校验规则的规范化、输入边界、文本保留和占位符语法。
 */
class I18nRulesTest {
    @Test
    void normalizesMessageKeyAndChecksLength() {
        assertThat(I18nRules.messageKey("WMS.Stock-not_found")).isEqualTo("wms.stock-not_found");
        assertThat(I18nRules.messageKey("a".repeat(160))).hasSize(160);
        assertThatIllegalArgumentException().isThrownBy(() -> I18nRules.messageKey("a".repeat(161)));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", " wms.stock", "wms.stock ", "wms..stock", "1stock", "中文", "a/b", "Key"})
    void rejectsInvalidMessageKey(String key) {
        assertThatIllegalArgumentException().isThrownBy(() -> I18nRules.messageKey(key));
    }

    @Test
    void normalizesSupportedLocaleFormats() {
        assertThat(I18nRules.localeCode("EN-us")).isEqualTo("en-US");
        assertThat(I18nRules.localeCode("zh-hant-tw")).isEqualTo("zh-Hant-TW");
        assertThat(I18nRules.localeCode("es-419")).isEqualTo("es-419");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "en_US", "und", "!", "en-u-ca-gregory", "en-US-!", "en-US-"})
    void rejectsLocaleOutsideCurrentSupportedFormat(String locale) {
        assertThatIllegalArgumentException().isThrownBy(() -> I18nRules.localeCode(locale));
    }

    @Test
    void normalizesOptionalContextAndChecksLength() {
        assertThat(I18nRules.context(null)).isNull();
        assertThat(I18nRules.context(" ")).isNull();
        assertThat(I18nRules.context(" note ")).isEqualTo("note");
        assertThat(I18nRules.context("a".repeat(1000))).hasSize(1000);
        assertThatIllegalArgumentException().isThrownBy(() -> I18nRules.context("a".repeat(1001)));
    }

    @Test
    void validatesVersion() {
        assertThat(I18nRules.version(0L)).isZero();
        assertThat(I18nRules.version(42L)).isEqualTo(42L);
        assertThatIllegalArgumentException().isThrownBy(() -> I18nRules.version(null));
        assertThatIllegalArgumentException().isThrownBy(() -> I18nRules.version(-1L));
    }

    @Test
    void extractsUniquePlaceholderPositionsRegardlessOfOrder() {
        assertThat(I18nRules.placeholders("{2} {0} {2} {1}")).containsExactlyInAnyOrder(0, 1, 2);
        assertThat(I18nRules.placeholders("plain text")).isEmpty();
        assertThat(I18nRules.placeholders("{0} < {1}")).containsExactlyInAnyOrder(0, 1);
        assertThat(I18nRules.translationText("<b>literal</b>")).isEqualTo("<b>literal</b>");
    }

    @ParameterizedTest
    @ValueSource(strings = {"{name}", "{0,number}", "{0", "0}", "{{0}}", "{2147483648}"})
    void rejectsInvalidPlaceholderSyntax(String pattern) {
        assertThatIllegalArgumentException().isThrownBy(() -> I18nRules.placeholders(pattern));
    }

    @Test
    void translationTextPreservesWhitespaceAndEnforcesBoundary() {
        assertThat(I18nRules.translationText(" text {0} ")).isEqualTo(" text {0} ");
        assertThat(I18nRules.translationText("a".repeat(4096))).hasSize(4096);
        assertThatIllegalArgumentException().isThrownBy(() -> I18nRules.translationText("a".repeat(4097)));
        assertThatIllegalArgumentException().isThrownBy(() -> I18nRules.translationText(" "));
        assertThatIllegalArgumentException().isThrownBy(() -> I18nRules.translationText("\ntext"));
        assertThatIllegalArgumentException().isThrownBy(() -> I18nRules.translationText("a\nb"));
    }
}
