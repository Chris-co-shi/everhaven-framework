package com.everhaven.i18n.store;

import com.everhaven.i18n.model.I18nMessage;
import com.everhaven.i18n.model.I18nMessageAggregate;
import com.everhaven.i18n.model.I18nTranslation;
import com.everhaven.i18n.model.Versioned;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 验证管理存储的查询与聚合写入结果契约、版本推进、错误传播和参数防御。
 */
class ValidatedI18nManagementStoreTest {
    private static final String KEY = "wms.stock";
    private static final String LOCALE = "en-US";
    private static final String TEXT = "Stock";
    private static final I18nMessageAggregate AGGREGATE = aggregate(KEY);
    private I18nManagementStore delegate;
    private ValidatedI18nManagementStore store;

    @BeforeEach
    void setUp() {
        delegate = mock(I18nManagementStore.class);
        store = new ValidatedI18nManagementStore(delegate);
    }

    @Test
    void acceptsMissingAndMatchingAggregate() {
        when(delegate.findAggregate(KEY)).thenReturn(Optional.empty());
        assertThat(store.findAggregate(KEY)).isEmpty();
        var snapshot = new Versioned<>(AGGREGATE, 3);
        when(delegate.findAggregate(KEY)).thenReturn(Optional.of(snapshot));
        assertThat(store.findAggregate(KEY)).contains(snapshot);
    }

    @Test
    void rejectsNullOptionalAndWrongAggregateIdentity() {
        when(delegate.findAggregate(KEY)).thenReturn(null);
        assertViolation("findAggregate", () -> store.findAggregate(KEY));
        when(delegate.findAggregate(KEY)).thenReturn(Optional.of(new Versioned<>(aggregate("other.key"), 3)));
        assertViolation("findAggregate", () -> store.findAggregate(KEY));
    }

    @Test
    void includesDisabledMessagesAndReturnsImmutableSnapshot() {
        var enabled = new Versioned<>(AGGREGATE.message(), 3);
        var disabled = new Versioned<>(new I18nMessage("other.key", null, false), 9);
        var source = new ArrayList<>(List.of(enabled, disabled));
        when(delegate.findAllMessages()).thenReturn(source);
        var result = store.findAllMessages();
        source.clear();
        assertThat(result).containsExactly(enabled, disabled);
        assertThatThrownBy(result::clear).isInstanceOf(UnsupportedOperationException.class);
        when(delegate.findAllMessages()).thenReturn(List.of());
        assertThat(store.findAllMessages()).isEmpty();
    }

    @Test
    void rejectsNullMessageListElementsAndDuplicateKeys() {
        var first = new Versioned<>(AGGREGATE.message(), 3);
        var sameKey = new Versioned<>(AGGREGATE.message(), 4);
        when(delegate.findAllMessages()).thenReturn(null);
        assertViolation("findAllMessages", store::findAllMessages);
        when(delegate.findAllMessages()).thenReturn(Arrays.asList(first, null));
        assertViolation("findAllMessages", store::findAllMessages);
        when(delegate.findAllMessages()).thenReturn(List.of(first, sameKey));
        assertViolation("findAllMessages", store::findAllMessages);
    }

    @Test
    void returnsImmutableDuplicateKeyHintsAndAllowsNoMatches() {
        var source = new ArrayList<>(List.of("other.key"));
        when(delegate.findDuplicateMessageKeys(KEY, LOCALE, TEXT)).thenReturn(source);
        var result = store.findDuplicateMessageKeys(KEY, LOCALE, TEXT);
        source.clear();
        assertThat(result).containsExactly("other.key");
        assertThatThrownBy(result::clear).isInstanceOf(UnsupportedOperationException.class);
        when(delegate.findDuplicateMessageKeys(KEY, LOCALE, TEXT)).thenReturn(List.of());
        assertThat(store.findDuplicateMessageKeys(KEY, LOCALE, TEXT)).isEmpty();
    }

    @Test
    void rejectsInvalidDuplicateKeyHints() {
        var invalid = Arrays.<List<String>>asList(null, Arrays.asList("other.key", null),
                List.of(KEY), List.of("other.key", "other.key"), List.of("Other.Key"), List.of("bad/key"));
        for (var result : invalid) {
            when(delegate.findDuplicateMessageKeys(KEY, LOCALE, TEXT)).thenReturn(result);
            assertViolation("findDuplicateMessageKeys", () -> store.findDuplicateMessageKeys(KEY, LOCALE, TEXT));
        }
    }

    @Test
    void acceptsCreatedAggregateAndStoreChosenNonNegativeInitialVersion() {
        var created = new Versioned<>(AGGREGATE, 8);
        when(delegate.create(AGGREGATE)).thenReturn(created);
        assertThat(store.create(AGGREGATE)).isSameAs(created);
        verify(delegate).create(AGGREGATE);
    }

    @Test
    void rejectsMissingOrDifferentCreatedState() {
        when(delegate.create(AGGREGATE)).thenReturn(null);
        assertViolation("create", () -> store.create(AGGREGATE));
        when(delegate.create(AGGREGATE)).thenReturn(new Versioned<>(aggregate("other.key"), 0));
        assertViolation("create", () -> store.create(AGGREGATE));
        when(delegate.create(AGGREGATE)).thenReturn(new Versioned<>(withoutTranslation(), 0));
        assertViolation("create", () -> store.create(AGGREGATE));
    }

    @Test
    void acceptsReplacementOnlyWithAdvancedVersionAndMatchingContent() {
        var saved = new Versioned<>(AGGREGATE, 7);
        when(delegate.replace(AGGREGATE, 3)).thenReturn(saved);
        assertThat(store.replace(AGGREGATE, 3)).isSameAs(saved);
        verify(delegate).replace(AGGREGATE, 3);
    }

    @Test
    void rejectsMissingChangedOrNonAdvancingReplacement() {
        when(delegate.replace(AGGREGATE, 3)).thenReturn(null);
        assertViolation("replace", () -> store.replace(AGGREGATE, 3));
        when(delegate.replace(AGGREGATE, 3)).thenReturn(new Versioned<>(withoutTranslation(), 4));
        assertViolation("replace", () -> store.replace(AGGREGATE, 3));
        when(delegate.replace(AGGREGATE, 3)).thenReturn(new Versioned<>(AGGREGATE, 3));
        assertViolation("replace", () -> store.replace(AGGREGATE, 3));
        when(delegate.replace(AGGREGATE, 3)).thenReturn(new Versioned<>(AGGREGATE, 2));
        assertViolation("replace", () -> store.replace(AGGREGATE, 3));
    }

    @Test
    void rejectsSuccessfulResultAtExhaustedVersion() {
        when(delegate.replace(AGGREGATE, Long.MAX_VALUE)).thenReturn(new Versioned<>(AGGREGATE, Long.MAX_VALUE));
        assertViolation("replace", () -> store.replace(AGGREGATE, Long.MAX_VALUE));
    }

    @Test
    void propagatesExpectedWriteRejectionsWithoutRetry() {
        var duplicate = new I18nStoreWriteException(I18nStoreWriteException.Reason.DUPLICATE_KEY);
        when(delegate.create(AGGREGATE)).thenThrow(duplicate);
        assertThatThrownBy(() -> store.create(AGGREGATE)).isSameAs(duplicate);
        for (var reason : List.of(I18nStoreWriteException.Reason.NOT_FOUND,
                I18nStoreWriteException.Reason.VERSION_CONFLICT, I18nStoreWriteException.Reason.VERSION_EXHAUSTED)) {
            var failure = new I18nStoreWriteException(reason);
            long expected = reason == I18nStoreWriteException.Reason.VERSION_EXHAUSTED ? Long.MAX_VALUE : 3;
            doThrow(failure).when(delegate).replace(AGGREGATE, expected);
            assertThatThrownBy(() -> store.replace(AGGREGATE, expected)).isSameAs(failure);
        }
        verify(delegate).create(AGGREGATE);
        verify(delegate, times(2)).replace(AGGREGATE, 3);
        verify(delegate).replace(AGGREGATE, Long.MAX_VALUE);
        verifyNoMoreInteractions(delegate);
    }

    @Test
    void rejectsInvalidInputsBeforeDelegating() {
        assertThatNullPointerException().isThrownBy(() -> new ValidatedI18nManagementStore(null));
        assertThatIllegalArgumentException().isThrownBy(() -> store.findAggregate(null));
        assertThatIllegalArgumentException().isThrownBy(() -> store.findAggregate("WMS.Stock"));
        assertThatIllegalArgumentException().isThrownBy(() -> store.findDuplicateMessageKeys(KEY, "EN-us", TEXT));
        assertThatIllegalArgumentException().isThrownBy(() -> store.findDuplicateMessageKeys(KEY, LOCALE, " "));
        assertThatIllegalArgumentException().isThrownBy(() -> store.findDuplicateMessageKeys(KEY, LOCALE, "{name}"));
        assertThatNullPointerException().isThrownBy(() -> store.create(null));
        assertThatNullPointerException().isThrownBy(() -> store.replace(null, 0));
        assertThatIllegalArgumentException().isThrownBy(() -> store.replace(AGGREGATE, -1));
        verifyNoInteractions(delegate);
    }

    @Test
    void propagatesInfrastructureFailuresForAllMethods() {
        var failure = new IllegalStateException("storage unavailable");
        when(delegate.findAggregate(KEY)).thenThrow(failure);
        when(delegate.findAllMessages()).thenThrow(failure);
        when(delegate.findDuplicateMessageKeys(KEY, LOCALE, TEXT)).thenThrow(failure);
        when(delegate.create(AGGREGATE)).thenThrow(failure);
        when(delegate.replace(AGGREGATE, 3)).thenThrow(failure);
        assertThatThrownBy(() -> store.findAggregate(KEY)).isSameAs(failure);
        assertThatThrownBy(store::findAllMessages).isSameAs(failure);
        assertThatThrownBy(() -> store.findDuplicateMessageKeys(KEY, LOCALE, TEXT)).isSameAs(failure);
        assertThatThrownBy(() -> store.create(AGGREGATE)).isSameAs(failure);
        assertThatThrownBy(() -> store.replace(AGGREGATE, 3)).isSameAs(failure);
    }

    @Test
    void writeExceptionPreservesReasonAndCause() {
        var cause = new IllegalStateException("constraint");
        var failure = new I18nStoreWriteException(I18nStoreWriteException.Reason.DUPLICATE_KEY, cause);
        assertThat(failure.reason()).isEqualTo(I18nStoreWriteException.Reason.DUPLICATE_KEY);
        assertThat(failure).hasCause(cause);
        assertThatNullPointerException().isThrownBy(() -> new I18nStoreWriteException(null));
    }

    private static void assertViolation(String method, org.assertj.core.api.ThrowableAssert.ThrowingCallable action) {
        assertThatThrownBy(action).isInstanceOf(I18nStoreContractException.class)
                .hasMessageContaining(method);
    }

    private static I18nMessageAggregate aggregate(String key) {
        return new I18nMessageAggregate(new I18nMessage(key, null),
                List.of(new I18nTranslation(key, LOCALE, TEXT)));
    }

    private static I18nMessageAggregate withoutTranslation() {
        return new I18nMessageAggregate(AGGREGATE.message(), List.of());
    }
}
