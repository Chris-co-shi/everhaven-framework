package com.everhaven.i18n.resolver;

import com.everhaven.i18n.model.I18nMessage;
import com.everhaven.i18n.model.I18nTranslation;
import com.everhaven.i18n.runtime.LocalBaseLocalePolicy;
import com.everhaven.i18n.store.I18nReadStore;
import com.everhaven.i18n.store.I18nStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class StoreI18nMessageResolverTest {
    private static final String KEY = "wms.stock.not_found";
    private static final String ID = "1001";
    private I18nReadStore store;
    private StoreI18nMessageResolver resolver;

    @BeforeEach
    void setUp() {
        store = mock(I18nReadStore.class);
        resolver = new StoreI18nMessageResolver(store, new LocalBaseLocalePolicy("zh-CN"));
    }

    @Test
    void prefersRequestedLocaleAndFormatsArguments() {
        enabled(KEY);
        when(store.findTranslations(List.of(ID), List.of("en-US", "zh-CN")))
                .thenReturn(List.of(translation("zh-CN", "库存 {0} 不存在"),
                        translation("en-US", "Stock {0} doesn't exist")));

        assertThat(resolver.resolve(KEY, Locale.US, "A-1"))
                .isEqualTo("Stock A-1 doesn't exist");
        verify(store).findMessage(KEY);
        verify(store).findTranslations(List.of(ID), List.of("en-US", "zh-CN"));
        verifyNoMoreInteractions(store);
    }

    @Test
    void fallsBackToBaseLocale() {
        enabled(KEY);
        when(store.findTranslations(List.of(ID), List.of("de-DE", "zh-CN")))
                .thenReturn(List.of(translation("zh-CN", "库存不存在")));

        assertThat(resolver.resolve(KEY, Locale.GERMANY)).isEqualTo("库存不存在");
    }

    @Test
    void nullLocaleQueriesBaseOnly() {
        enabled(KEY);
        when(store.findTranslations(List.of(ID), List.of("zh-CN")))
                .thenReturn(List.of(translation("zh-CN", "库存不存在")));

        assertThat(resolver.resolve(KEY, null)).isEqualTo("库存不存在");
        verify(store).findTranslations(List.of(ID), List.of("zh-CN"));
    }

    @Test
    void missingMessageReturnsKeyWithoutTranslationQuery() {
        assertThat(resolver.resolve(KEY, Locale.US)).isEqualTo(KEY);
        verify(store).findMessage(KEY);
        verifyNoMoreInteractions(store);
    }

    @Test
    void disabledMessageReturnsKeyWithoutTranslationQuery() {
        when(store.findMessage(KEY)).thenReturn(Optional.of(new I18nMessage(
                KEY, null, false)));

        assertThat(resolver.resolve(KEY, Locale.US)).isEqualTo(KEY);
        verify(store).findMessage(KEY);
        verifyNoMoreInteractions(store);
    }

    @Test
    void missingTranslationsReturnKey() {
        enabled(KEY);
        when(store.findTranslations(List.of(ID), List.of("en-US", "zh-CN")))
                .thenReturn(List.of());

        assertThat(resolver.resolve(KEY, Locale.US)).isEqualTo(KEY);
    }

    @Test
    void frameworkPrefixDoesNotChangeMessageSource() {
        String key = "framework.error.internal";
        enabled(key);
        when(store.findTranslations(List.of(ID), List.of("en-US", "zh-CN")))
                .thenReturn(List.of(translation("en-US", "Owner-specific text")));

        assertThat(resolver.resolve(key, Locale.US)).isEqualTo("Owner-specific text");
        verify(store).findMessage(key);
    }

    @Test
    void returnsRawPatternWithoutArguments() {
        enabled(KEY);
        when(store.findTranslations(List.of(ID), List.of("en-US", "zh-CN")))
                .thenReturn(List.of(translation("en-US", "It's {0}")));

        assertThat(resolver.resolve(KEY, Locale.US)).isEqualTo("It's {0}");
    }

    @Test
    void readsLatestTranslationWithoutRecreatingResolver() {
        enabled(KEY);
        when(store.findTranslations(List.of(ID), List.of("en-US", "zh-CN")))
                .thenReturn(List.of(translation("en-US", "Before")))
                .thenReturn(List.of(translation("en-US", "After")));

        assertThat(resolver.resolve(KEY, Locale.US)).isEqualTo("Before");
        assertThat(resolver.resolve(KEY, Locale.US)).isEqualTo("After");
        verify(store, times(2)).findTranslations(List.of(ID), List.of("en-US", "zh-CN"));
    }

    @Test
    void propagatesMessageReadFailure() {
        var failure = new IllegalStateException("store unavailable");
        when(store.findMessage(KEY)).thenThrow(failure);

        assertThatThrownBy(() -> resolver.resolve(KEY, Locale.US)).isSameAs(failure);
    }

    @Test
    void propagatesTranslationReadFailure() {
        enabled(KEY);
        var failure = new IllegalStateException("store unavailable");
        when(store.findTranslations(List.of(ID), List.of("en-US", "zh-CN"))).thenThrow(failure);

        assertThatThrownBy(() -> resolver.resolve(KEY, Locale.US)).isSameAs(failure);
    }

    @Test
    void rejectsInvalidArgumentsBeforeAccessingStore() {
        assertThatIllegalArgumentException().isThrownBy(() -> resolver.resolve(null, Locale.US));
        assertThatIllegalArgumentException().isThrownBy(() -> resolver.resolve(" ", Locale.US));
        assertThatNullPointerException().isThrownBy(() -> resolver.resolve(KEY, Locale.US, (Object[]) null));
        verifyNoInteractions(store);
    }

    private void enabled(String key) {
        when(store.findMessage(key)).thenReturn(Optional.of(new I18nMessage(key, null, true)));
    }

    private I18nTranslation translation(String locale, String text) {
        return new I18nTranslation("t-" + locale,  locale, text);
    }
}
