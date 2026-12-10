package com.everhaven.i18n.format;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Locale;

import static org.assertj.core.api.Assertions.*;

/**
 * 验证共享格式化语法、单引号字面量、有效语言格式化以及非法占位符的拒绝行为。
 */
class I18nMessageFormatterTest {
    @Test
    void formatsRepeatedPositionsAndLiteralApostrophesWithoutTrimming() {
        assertThat(I18nMessageFormatter.format(" It's {1} < {0}, {1} ", Locale.US, "B", "A"))
                .isEqualTo(" It's A < B, A ");
        assertThat(I18nMessageFormatter.placeholders("{1} {0} {1}"))
                .containsExactlyInAnyOrder(0, 1);
    }

    @Test
    void preservesTemplateWhenNoArgumentsProvided() {
        assertThat(I18nMessageFormatter.format("It's {0}", Locale.US)).isEqualTo("It's {0}");
    }

    @Test
    void appliesEffectiveLocaleToNumberArguments() {
        assertThat(I18nMessageFormatter.format("{0}", Locale.US, 1234)).isEqualTo("1,234");
        assertThat(I18nMessageFormatter.format("{0}", Locale.GERMANY, 1234)).isEqualTo("1.234");
    }

    @ParameterizedTest
    @ValueSource(strings = {"{name}", "{0,number}", "{{0}}", "{0", "0}", "{2147483648}"})
    void validationAndFormattingRejectSameMalformedSyntax(String pattern) {
        assertThatIllegalArgumentException().isThrownBy(() -> I18nMessageFormatter.placeholders(pattern));
        assertThatIllegalArgumentException().isThrownBy(() -> I18nMessageFormatter.format(pattern, Locale.US, "x"));
    }
}
