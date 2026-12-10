package com.everhaven.i18n.model;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.*;

/**
 * 验证译文包的语言与消息键约束、防御性复制及不可变映射。
 */
class I18nBundleTest {
    @Test
    void copiesInputMapAndExposesImmutableMessages() {
        var source = new HashMap<>(Map.of("wms.title", "Warehouse"));
        var bundle = new I18nBundle("en-US", "en-US", source);

        source.put("wms.title", "Changed");
        assertThat(bundle.requestedLocale()).isEqualTo("en-US");
        assertThat(bundle.effectiveLocale()).isEqualTo("en-US");
        assertThat(bundle.messages()).containsExactlyEntriesOf(Map.of("wms.title", "Warehouse"));
        assertThatThrownBy(() -> bundle.messages().put("other", "value"))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void rejectsNullMapKeysAndValues() {
        var source = new HashMap<String, String>();
        source.put(null, "value");
        assertThatNullPointerException().isThrownBy(() -> new I18nBundle(null, "zh-CN", source));
        source.clear();
        source.put("key", null);
        assertThatNullPointerException().isThrownBy(() -> new I18nBundle(null, "zh-CN", source));
    }

    @Test
    void rejectsInvalidEffectiveLocaleButPreservesOriginalRequest() {
        var bundle = new I18nBundle("invalid!", "ZH-cn", Map.of());
        assertThat(bundle.requestedLocale()).isEqualTo("invalid!");
        assertThat(bundle.effectiveLocale()).isEqualTo("zh-CN");
        assertThatIllegalArgumentException().isThrownBy(() -> new I18nBundle(null, null, Map.of()));
        assertThatIllegalArgumentException().isThrownBy(() -> new I18nBundle(null, "en-US-!", Map.of()));
    }

    @Test
    void rejectsInvalidKeysBlankTextAndNullMap() {
        assertThatIllegalArgumentException().isThrownBy(() ->
                new I18nBundle(null, "en-US", Map.of("WMS.Title", "Text")));
        assertThatIllegalArgumentException().isThrownBy(() ->
                new I18nBundle(null, "en-US", Map.of("bad/key", "Text")));
        assertThatIllegalArgumentException().isThrownBy(() ->
                new I18nBundle(null, "en-US", Map.of("wms.title", " ")));
        assertThatNullPointerException().isThrownBy(() -> new I18nBundle(null, "en-US", null));
    }

    @Test
    void acceptsEmptyBundle() {
        assertThat(new I18nBundle(null, "zh-CN", Map.of()).messages()).isEmpty();
    }
}
