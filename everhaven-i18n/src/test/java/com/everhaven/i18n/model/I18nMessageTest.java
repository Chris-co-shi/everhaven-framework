package com.everhaven.i18n.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.*;

/**
 * 验证消息定义的稳定键、翻译上下文规范化及默认启用行为。
 */
class I18nMessageTest {
    @Test
    void normalizesKeyAndOptionalContext() {
        var message = new I18nMessage("WMS.Stock", " context ", false);
        assertThat(message.messageKey()).isEqualTo("wms.stock");
        assertThat(message.context()).isEqualTo("context");
        assertThat(message.enabled()).isFalse();
        assertThat(new I18nMessage("wms.stock", " ").context()).isNull();
    }

    @Test
    void defaultsToEnabledOnlyWithConvenienceConstructor() {
        assertThat(new I18nMessage("wms.stock", null).enabled()).isTrue();
        assertThat(new I18nMessage("wms.stock", null, false).enabled()).isFalse();
    }

    @Test
    void rejectsUnknownBoxedStatusInsteadOfSilentlyEnabling() {
        Boolean unknown = null;
        assertThatNullPointerException().isThrownBy(() ->
                new I18nMessage("wms.stock", null, unknown));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "bad/key", "a..b"})
    void rejectsInvalidMessageKey(String key) {
        assertThatIllegalArgumentException().isThrownBy(() -> new I18nMessage(key, null));
    }

    @Test
    void rejectsOversizedContext() {
        assertThatIllegalArgumentException().isThrownBy(() ->
                new I18nMessage("wms.stock", "a".repeat(1001)));
    }
}
