package com.everhaven.i18n.resolver;

import com.everhaven.i18n.model.I18nMessage;
import com.everhaven.i18n.model.I18nTranslation;
import com.everhaven.i18n.runtime.LocalBaseLocalePolicy;
import com.everhaven.i18n.store.I18nReadStore;
import com.everhaven.i18n.store.I18nStoreContractException;
import com.everhaven.i18n.runtime.I18nLocalePolicy;
import com.everhaven.i18n.support.SingleMessageReadStore;
import com.everhaven.i18n.support.ReadOnlyTestUnitOfWork;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 验证单消息解析的候选语言优先级、查询次数、禁用与缺失行为、故障传播及存储契约防御。
 */
class StoreI18nMessageResolverTest {
    private static final String KEY = "wms.stock.not_found";
    private I18nReadStore store;
    private StoreI18nMessageResolver resolver;

    @BeforeEach
    void setUp() {
        store = mock(I18nReadStore.class);
        resolver = new StoreI18nMessageResolver(new ReadOnlyTestUnitOfWork(store), new LocalBaseLocalePolicy("zh-CN"));
    }

    @Test
    void prefersRequestedLocaleAndFormatsArguments() {
        enabled(KEY);
        when(store.findTranslations(List.of(KEY), List.of("en-US", "en", "zh-CN", "zh")))
                .thenReturn(List.of(translation("zh-CN", "库存 {0} 不存在"),
                        translation("en-US", "Stock {0} doesn't exist")));

        assertThat(resolver.resolve(KEY, Locale.US, "A-1"))
                .isEqualTo("Stock A-1 doesn't exist");
        verify(store).findMessage(KEY);
        verify(store).findTranslations(List.of(KEY), List.of("en-US", "en", "zh-CN", "zh"));
        verifyNoMoreInteractions(store);
    }

    @Test
    void fallsBackToBaseLocale() {
        enabled(KEY);
        when(store.findTranslations(List.of(KEY), List.of("de-DE", "de", "zh-CN", "zh")))
                .thenReturn(List.of(translation("zh-CN", "库存不存在")));

        assertThat(resolver.resolve(KEY, Locale.GERMANY)).isEqualTo("库存不存在");
    }

    @Test
    void nullLocaleQueriesBaseHierarchyOnly() {
        enabled(KEY);
        when(store.findTranslations(List.of(KEY), List.of("zh-CN", "zh")))
                .thenReturn(List.of(translation("zh-CN", "库存不存在")));

        assertThat(resolver.resolve(KEY, null)).isEqualTo("库存不存在");
        verify(store).findTranslations(List.of(KEY), List.of("zh-CN", "zh"));
    }

    @Test
    void missingMessageReturnsKeyWithoutTranslationQuery() {
        var missing = new SingleMessageReadStore(KEY, Optional.empty());
        var resolver = new StoreI18nMessageResolver(new ReadOnlyTestUnitOfWork(missing), new LocalBaseLocalePolicy("zh-CN"));

        assertThat(resolver.resolve(KEY, Locale.US)).isEqualTo(KEY);
        assertThat(missing.lookupCount()).isEqualTo(1);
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
        when(store.findTranslations(List.of(KEY), List.of("en-US", "en", "zh-CN", "zh")))
                .thenReturn(List.of());

        assertThat(resolver.resolve(KEY, Locale.US)).isEqualTo(KEY);
    }

    @Test
    void frameworkPrefixDoesNotChangeMessageSource() {
        String key = "framework.error.internal";
        enabled(key);
        when(store.findTranslations(List.of(key), List.of("en-US", "en", "zh-CN", "zh")))
                .thenReturn(List.of(new I18nTranslation(key, "en-US", "Owner-specific text")));

        assertThat(resolver.resolve(key, Locale.US)).isEqualTo("Owner-specific text");
        verify(store).findMessage(key);
    }

    @Test
    void returnsRawPatternWithoutArguments() {
        enabled(KEY);
        when(store.findTranslations(List.of(KEY), List.of("en-US", "en", "zh-CN", "zh")))
                .thenReturn(List.of(translation("en-US", "It's {0}")));

        assertThat(resolver.resolve(KEY, Locale.US)).isEqualTo("It's {0}");
    }

    @Test
    void readsLatestTranslationWithoutRecreatingResolver() {
        enabled(KEY);
        when(store.findTranslations(List.of(KEY), List.of("en-US", "en", "zh-CN", "zh")))
                .thenReturn(List.of(translation("en-US", "Before")))
                .thenReturn(List.of(translation("en-US", "After")));

        assertThat(resolver.resolve(KEY, Locale.US)).isEqualTo("Before");
        assertThat(resolver.resolve(KEY, Locale.US)).isEqualTo("After");
        verify(store, times(2)).findTranslations(List.of(KEY), List.of("en-US", "en", "zh-CN", "zh"));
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
        when(store.findTranslations(List.of(KEY), List.of("en-US", "en", "zh-CN", "zh"))).thenThrow(failure);

        assertThatThrownBy(() -> resolver.resolve(KEY, Locale.US)).isSameAs(failure);
    }

    @Test
    void rejectsInvalidArgumentsBeforeAccessingStore() {
        assertThatIllegalArgumentException().isThrownBy(() -> resolver.resolve(null, Locale.US));
        assertThatIllegalArgumentException().isThrownBy(() -> resolver.resolve(" ", Locale.US));
        assertThatNullPointerException().isThrownBy(() -> resolver.resolve(KEY, Locale.US, (Object[]) null));
        verifyNoInteractions(store);
    }

    @Test
    void rejectsNullOptionalInsteadOfFallingBack() {
        when(store.findMessage(KEY)).thenReturn(null);
        assertThatThrownBy(() -> resolver.resolve(KEY, Locale.US))
                .isInstanceOf(I18nStoreContractException.class).hasMessageContaining("findMessage");
        verifyNoMoreInteractionsAfterMessage();
    }

    @Test
    void rejectsMismatchedMessageEvenIfDisabled() {
        when(store.findMessage(KEY)).thenReturn(Optional.of(new I18nMessage("other.key", null, false)));
        assertThatThrownBy(() -> resolver.resolve(KEY, Locale.US))
                .isInstanceOf(I18nStoreContractException.class);
        verifyNoMoreInteractionsAfterMessage();
    }

    @Test
    void rejectsOutOfScopeTranslationThroughResolver() {
        enabled(KEY);
        when(store.findTranslations(List.of(KEY), List.of("en-US", "en", "zh-CN", "zh")))
                .thenReturn(List.of(new I18nTranslation("other.key", "en-US", "Wrong")));
        assertThatThrownBy(() -> resolver.resolve(KEY, Locale.US))
                .isInstanceOf(I18nStoreContractException.class);
    }

    @Test
    void normalizesQueryKeyButPreservesOriginalFallback() {
        var missing = new SingleMessageReadStore(KEY, Optional.empty());
        var resolver = new StoreI18nMessageResolver(new ReadOnlyTestUnitOfWork(missing), new LocalBaseLocalePolicy("zh-CN"));

        assertThat(resolver.resolve("WMS.STOCK.NOT_FOUND", Locale.US))
                .isEqualTo("WMS.STOCK.NOT_FOUND");
        assertThat(missing.lookupCount()).isEqualTo(1);
    }

    @Test
    void rejectsInvalidLocalePolicyOutput() {
        enabled(KEY);
        var policy = mock(I18nLocalePolicy.class);
        when(policy.effectiveLocale("en-US")).thenReturn(null);
        var invalid = new StoreI18nMessageResolver(new ReadOnlyTestUnitOfWork(store), policy);
        assertThatThrownBy(() -> invalid.resolve(KEY, Locale.US))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("effectiveLocale");
        verifyNoMoreInteractionsAfterMessage();
    }

    @Test
    void rejectsNullDependencies() {
        assertThatNullPointerException().isThrownBy(() ->
                new StoreI18nMessageResolver(null, new LocalBaseLocalePolicy("zh-CN")));
        assertThatNullPointerException().isThrownBy(() ->
                new StoreI18nMessageResolver(new ReadOnlyTestUnitOfWork(store), null));
    }

    @Test
    void requestedLanguageParentPrecedesBaseLocale() {
        enabled(KEY);
        when(store.findTranslations(List.of(KEY), List.of("en-GB", "en", "zh-CN", "zh")))
                .thenReturn(List.of(translation("zh-CN", "基础"), translation("en", "English")));
        assertThat(resolver.resolve(KEY, Locale.UK)).isEqualTo("English");
    }

    private void verifyNoMoreInteractionsAfterMessage() {
        verify(store).findMessage(KEY);
        verifyNoMoreInteractions(store);
    }

    private void enabled(String key) {
        when(store.findMessage(key)).thenReturn(Optional.of(new I18nMessage(key, null, true)));
    }

    private I18nTranslation translation(String locale, String text) {
        return new I18nTranslation(KEY, locale, text);
    }
}
