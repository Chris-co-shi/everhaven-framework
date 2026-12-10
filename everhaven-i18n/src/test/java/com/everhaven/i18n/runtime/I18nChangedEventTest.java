package com.everhaven.i18n.runtime;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;

/**
 * 验证失效事件的消息身份、聚合版本、语言范围及字段组合约束。
 */
class I18nChangedEventTest {
    @Test
    void createsExplicitScopesAndNormalizesIdentity() {
        var all = I18nChangedEvent.allLocales("WMS.Stock", 0);
        assertThat(all.messageKey()).isEqualTo("wms.stock");
        assertThat(all.scope()).isEqualTo(I18nChangedEvent.Scope.ALL_LOCALES);
        assertThat(all.localeCode()).isNull();
        var locale = I18nChangedEvent.locale("wms.stock", 5, "EN-us");
        assertThat(locale.scope()).isEqualTo(I18nChangedEvent.Scope.LOCALE);
        assertThat(locale.localeCode()).isEqualTo("en-US");
        assertThat(locale.version()).isEqualTo(5);
    }

    @Test
    void rejectsInvalidScopeCombinationsAndVersions() {
        assertThatIllegalArgumentException().isThrownBy(() ->
                new I18nChangedEvent("wms.stock", 0, I18nChangedEvent.Scope.ALL_LOCALES, "en-US"));
        assertThatIllegalArgumentException().isThrownBy(() -> I18nChangedEvent.locale("wms.stock", 0, null));
        assertThatIllegalArgumentException().isThrownBy(() -> I18nChangedEvent.locale("wms.stock", 0, "*"));
        assertThatIllegalArgumentException().isThrownBy(() -> I18nChangedEvent.allLocales("wms.stock", -1));
        assertThatNullPointerException().isThrownBy(() -> new I18nChangedEvent("wms.stock", 0, null, null));
    }
}
