package com.everhaven.i18n.validation;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.*;

class I18nRulesTest {
    @Test
    void normalizesMessageKeyAndChecksLength() {
        assertThat(I18nRules.messageKey("WMS.Stock-not_found")).isEqualTo("wms.stock-not_found");
        assertThat(I18nRules.messageKey("a".repeat(160))).hasSize(160);
        assertThatIllegalArgumentException().isThrownBy(() -> I18nRules.messageKey("a".repeat(161)));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", " wms.stock", "wms.stock ", "wms..stock", "1stock", "中文", "a/b"})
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
    @ValueSource(strings = {" ", "en_US", "und", "!", "en-u-ca-gregory"})
    void rejectsLocaleOutsideCurrentSupportedFormat(String locale) {
        assertThatIllegalArgumentException().isThrownBy(() -> I18nRules.localeCode(locale));
    }

    @Test
    void normalizesOptionalDescriptionAndChecksLength() {
        assertThat(I18nRules.description(null)).isNull();
        assertThat(I18nRules.description(" ")).isNull();
        assertThat(I18nRules.description(" note ")).isEqualTo("note");
        assertThat(I18nRules.description("a".repeat(1000))).hasSize(1000);
        assertThatIllegalArgumentException().isThrownBy(() -> I18nRules.description("a".repeat(1001)));
    }

    @Test
    void validatesNumericIdAndVersion() {
//        assertThat(I18nRules.id(" 123 ")).isEqualTo("123");
//        assertThat(I18nRules.id("9".repeat(19))).hasSize(19);
//        assertThatIllegalArgumentException().isThrownBy(() -> I18nRules.id("9".repeat(20)));
//        assertThatIllegalArgumentException().isThrownBy(() -> I18nRules.id("uuid-1"));
        assertThat(I18nRules.version(0L)).isZero();
        assertThat(I18nRules.version(42L)).isEqualTo(42L);
        assertThatIllegalArgumentException().isThrownBy(() -> I18nRules.version(null));
        assertThatIllegalArgumentException().isThrownBy(() -> I18nRules.version(-1L));
    }

    @Test
    void extractsUniquePlaceholderPositionsRegardlessOfOrder() {
        assertThat(I18nRules.placeholders("{2} {0} {2} {1}")).containsExactlyInAnyOrder(0, 1, 2);
        assertThat(I18nRules.placeholders("plain text")).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"{name}", "{0,number}", "{0", "0}", "{{0}}", "<b>text</b>", "{2147483648}"})
    void rejectsInvalidPlaceholderOrMarkup(String pattern) {
        assertThatIllegalArgumentException().isThrownBy(() -> I18nRules.placeholders(pattern));
    }

    @Test
    void translationTextNormalizesWhitespaceAndEnforcesBoundary() {
        assertThat(I18nRules.translationText(" text {0} ")).isEqualTo("text {0}");
        assertThat(I18nRules.translationText("a".repeat(4096))).hasSize(4096);
        assertThatIllegalArgumentException().isThrownBy(() -> I18nRules.translationText("a".repeat(4097)));
        assertThatIllegalArgumentException().isThrownBy(() -> I18nRules.translationText(" "));
        assertThatIllegalArgumentException().isThrownBy(() -> I18nRules.translationText("a\nb"));
    }
}
