package com.everhaven.i18n.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.*;

/**
 * 验证译文身份规范化、原始文本保留、非法输入和长度约束。
 */
class I18nTranslationTest {
    @Test
    void normalizesIdentityButPreservesText() {
        var translation = new I18nTranslation("WMS.Stock", "EN-us", " It's {0} ");
        assertThat(translation.messageKey()).isEqualTo("wms.stock");
        assertThat(translation.localeCode()).isEqualTo("en-US");
        assertThat(translation.messageText()).isEqualTo(" It's {0} ");
    }

    @Test
    void rejectsInvalidIdentity() {
        assertThatIllegalArgumentException().isThrownBy(() ->
                new I18nTranslation(null, "en-US", "Text"));
        assertThatIllegalArgumentException().isThrownBy(() ->
                new I18nTranslation("wms.stock", null, "Text"));
        assertThatIllegalArgumentException().isThrownBy(() ->
                new I18nTranslation("wms.stock", "en-US-!", "Text"));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "{name}", "{0,number}", "{{0}}", "a\nb", "{2147483648}"})
    void rejectsInvalidText(String text) {
        assertThatIllegalArgumentException().isThrownBy(() ->
                new I18nTranslation("wms.stock", "en-US", text));
    }

    @Test
    void rejectsOversizedText() {
        assertThatIllegalArgumentException().isThrownBy(() ->
                new I18nTranslation("wms.stock", "en-US", "a".repeat(4097)));
    }
}
