package com.everhaven.i18n.store;

import com.everhaven.i18n.model.I18nMessage;
import com.everhaven.i18n.model.I18nTranslation;
import com.everhaven.i18n.support.SingleMessageReadStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 验证运行时存储的查询范围、规范化输入、唯一性、空集合及不可变返回结果。
 */
class ValidatedI18nReadStoreTest {
    private static final String KEY = "wms.stock";
    private static final List<String> KEYS = List.of(KEY);
    private static final List<String> LOCALES = List.of("en-US", "zh-CN");
    private I18nReadStore delegate;
    private ValidatedI18nReadStore store;

    @BeforeEach
    void setUp() {
        delegate = mock(I18nReadStore.class);
        store = new ValidatedI18nReadStore(delegate);
    }

    @Test
    void acceptsMissingAndDisabledMessages() {
        var missing = new SingleMessageReadStore(KEY, Optional.empty());
        assertThat(new ValidatedI18nReadStore(missing).findMessage(KEY)).isEmpty();
        assertThat(missing.lookupCount()).isEqualTo(1);

        var disabled = new I18nMessage(KEY, null, false);
        var existing = new SingleMessageReadStore(KEY, Optional.of(disabled));
        assertThat(new ValidatedI18nReadStore(existing).findMessage(KEY)).contains(disabled);
        assertThat(existing.lookupCount()).isEqualTo(1);
    }

    @Test
    void rejectsNullOptionalAndWrongMessageIdentity() {
        when(delegate.findMessage(KEY)).thenReturn(null);
        assertThatThrownBy(() -> store.findMessage(KEY))
                .isInstanceOf(I18nStoreContractException.class).hasMessageContaining("findMessage");
        when(delegate.findMessage(KEY)).thenReturn(Optional.of(new I18nMessage("other.key", null)));
        assertThatThrownBy(() -> store.findMessage(KEY))
                .isInstanceOf(I18nStoreContractException.class).hasMessageContaining("findMessage");
    }

    @Test
    void validatesEnabledMessagesAndReturnsImmutableSnapshot() {
        var message = new I18nMessage(KEY, null);
        var source = new ArrayList<>(List.of(message));
        when(delegate.findEnabledMessages()).thenReturn(source);
        var result = store.findEnabledMessages();
        source.clear();

        assertThat(result).containsExactly(message);
        assertThatThrownBy(result::clear).isInstanceOf(UnsupportedOperationException.class);
        when(delegate.findEnabledMessages()).thenReturn(List.of());
        assertThat(store.findEnabledMessages()).isEmpty();
    }

    @Test
    void rejectsInvalidEnabledMessageResults() {
        var message = new I18nMessage(KEY, null);
        when(delegate.findEnabledMessages()).thenReturn(null);
        assertEnabledViolation();
        when(delegate.findEnabledMessages()).thenReturn(Arrays.asList(message, null));
        assertEnabledViolation();
        when(delegate.findEnabledMessages()).thenReturn(List.of(new I18nMessage(KEY, null, false)));
        assertEnabledViolation();
        when(delegate.findEnabledMessages()).thenReturn(List.of(message, message));
        assertEnabledViolation();
    }

    @Test
    void acceptsPartialTranslationResultAndReturnsImmutableSnapshot() {
        var translation = translation(KEY, "en-US");
        var source = new ArrayList<>(List.of(translation));
        when(delegate.findTranslations(KEYS, LOCALES)).thenReturn(source);
        var result = store.findTranslations(KEYS, LOCALES);
        source.clear();

        assertThat(result).containsExactly(translation);
        assertThatThrownBy(result::clear).isInstanceOf(UnsupportedOperationException.class);
        verify(delegate).findTranslations(KEYS, LOCALES);
    }

    @Test
    void acceptsEmptyResultAndSkipsEmptyRequests() {
        assertThat(store.findTranslations(List.of(), LOCALES)).isEmpty();
        assertThat(store.findTranslations(KEYS, List.of())).isEmpty();
        verifyNoInteractions(delegate);
        when(delegate.findTranslations(KEYS, LOCALES)).thenReturn(List.of());
        assertThat(store.findTranslations(KEYS, LOCALES)).isEmpty();
        verify(delegate).findTranslations(KEYS, LOCALES);
    }

    @Test
    void rejectsNullTranslationContainerAndElements() {
        when(delegate.findTranslations(KEYS, LOCALES)).thenReturn(null);
        assertTranslationViolation();
        when(delegate.findTranslations(KEYS, LOCALES)).thenReturn(Arrays.asList(translation(KEY, "en-US"), null));
        assertTranslationViolation();
    }

    @Test
    void rejectsOutOfScopeAndDuplicateTranslations() {
        when(delegate.findTranslations(KEYS, LOCALES)).thenReturn(List.of(translation("other.key", "en-US")));
        assertTranslationViolation();
        when(delegate.findTranslations(KEYS, LOCALES)).thenReturn(List.of(translation(KEY, "de-DE")));
        assertTranslationViolation();
        when(delegate.findTranslations(KEYS, LOCALES)).thenReturn(
                List.of(translation(KEY, "en-US"), new I18nTranslation(KEY, "en-US", "Different")));
        assertTranslationViolation();
    }

    @Test
    void acceptsSameLocaleForDifferentKeysAndSameKeyForDifferentLocales() {
        var keys = List.of(KEY, "other.key");
        var first = translation(KEY, "en-US");
        var second = translation("other.key", "en-US");
        var third = translation(KEY, "zh-CN");
        when(delegate.findTranslations(keys, LOCALES)).thenReturn(List.of(first, second, third));
        assertThat(store.findTranslations(keys, LOCALES)).containsExactly(first, second, third);
    }

    @Test
    void deduplicatesInputsAndPreservesBatchOrder() {
        when(delegate.findTranslations(KEYS, LOCALES)).thenReturn(List.of());
        assertThat(store.findTranslations(List.of(KEY, KEY), List.of("en-US", "zh-CN", "en-US"))).isEmpty();
        verify(delegate).findTranslations(KEYS, LOCALES);
        verifyNoMoreInteractions(delegate);
    }

    @Test
    void rejectsInvalidInputsBeforeDelegating() {
        assertThatIllegalArgumentException().isThrownBy(() -> store.findMessage("WMS.Stock"));
        assertThatIllegalArgumentException().isThrownBy(() -> store.findMessage(null));
        assertThatIllegalArgumentException().isThrownBy(() -> store.findTranslations(KEYS, List.of("EN-us")));
        assertThatIllegalArgumentException().isThrownBy(() -> store.findTranslations(Arrays.asList(KEY, null), LOCALES));
        assertThatNullPointerException().isThrownBy(() -> store.findTranslations(null, LOCALES));
        verifyNoInteractions(delegate);
    }

    @Test
    void propagatesOriginalAccessFailureForAllMethods() {
        var failure = new IllegalStateException("storage unavailable");
        when(delegate.findMessage(KEY)).thenThrow(failure);
        when(delegate.findEnabledMessages()).thenThrow(failure);
        when(delegate.findTranslations(KEYS, LOCALES)).thenThrow(failure);

        assertThatThrownBy(() -> store.findMessage(KEY)).isSameAs(failure);
        assertThatThrownBy(store::findEnabledMessages).isSameAs(failure);
        assertThatThrownBy(() -> store.findTranslations(KEYS, LOCALES)).isSameAs(failure);
    }

    private void assertEnabledViolation() {
        assertThatThrownBy(store::findEnabledMessages)
                .isInstanceOf(I18nStoreContractException.class).hasMessageContaining("findEnabledMessages");
    }

    private void assertTranslationViolation() {
        assertThatThrownBy(() -> store.findTranslations(KEYS, LOCALES))
                .isInstanceOf(I18nStoreContractException.class).hasMessageContaining("findTranslations");
    }

    private I18nTranslation translation(String key, String locale) {
        return new I18nTranslation(key, locale, "Text");
    }
}
