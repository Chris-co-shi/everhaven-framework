package com.everhaven.i18n.management;

import com.everhaven.i18n.model.*;
import com.everhaven.i18n.resolver.StoreI18nMessageResolver;
import com.everhaven.i18n.runtime.*;
import com.everhaven.i18n.store.*;
import com.everhaven.i18n.support.InMemoryI18nUnitOfWork;
import com.everhaven.i18n.transaction.ValidatedI18nUnitOfWork;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 通过内存工作单元验证管理用例、聚合版本、业务不变量、事务回滚与提交后通知；不代替真实数据库集成测试。
 */
class I18nManagementServiceTest {
    private static final String KEY = "wms.stock";
    private InMemoryI18nUnitOfWork raw;
    private I18nManagementService service;
    private List<I18nChangedEvent> events;

    @BeforeEach
    void setUp() {
        raw = new InMemoryI18nUnitOfWork();
        events = new ArrayList<>();
        service = new I18nManagementService(raw, new LocalBaseLocalePolicy("zh-CN"), events::add);
    }

    @Test
    void createsMessageWithDefaultEnabledAndReturnsAggregateVersion() {
        var saved = service.createMessage("WMS.Stock", " note ");
        assertThat(saved.value().message()).isEqualTo(new I18nMessage(KEY, "note"));
        assertThat(saved.value().translations()).isEmpty();
        assertThat(service.message(KEY)).isEqualTo(saved);
        assertThat(service.messages()).containsExactly(new Versioned<>(saved.value().message(), saved.version()));
        assertThat(events).containsExactly(I18nChangedEvent.allLocales(KEY, saved.version()));
    }

    @Test
    void createsDisabledMessageWithoutNotificationButIncludesInManagementList() {
        var saved = service.createMessage(KEY, null, false);
        assertThat(saved.value().message().enabled()).isFalse();
        assertThat(service.messages()).containsExactly(new Versioned<>(saved.value().message(), saved.version()));
        assertThat(events).isEmpty();
    }

    @Test
    void rejectsDuplicateKeyAndKeepsOriginalState() {
        var initial = service.createMessage(KEY, "Original");
        assertFailure("message_key_conflict", I18nFailure.Kind.CONFLICT,
                () -> service.createMessage(KEY, "Replacement"));
        assertThat(service.message(KEY)).isEqualTo(initial);
        assertThat(events).hasSize(1);
    }

    @Test
    void updateContextPreservesTranslationsAndDoesNotInvalidateBundle() {
        var created = service.createMessage(KEY, null);
        var translated = service.saveTranslation(KEY, "en-US", "Stock", created.version());
        events.clear();
        var updated = service.updateMessage(KEY, "new context", true, translated.version());
        assertThat(updated.value().message().context()).isEqualTo("new context");
        assertThat(updated.value().translations()).isEqualTo(translated.value().translations());
        assertThat(updated.version()).isGreaterThan(translated.version());
        assertThat(events).isEmpty();
    }

    @Test
    void togglingEnabledInvalidatesAllLocalesAndRetainsTranslations() {
        var created = service.createMessage(KEY, null);
        var translated = service.saveTranslation(KEY, "en-US", "Stock", created.version());
        events.clear();
        var disabled = service.updateMessage(KEY, null, false, translated.version());
        var enabled = service.updateMessage(KEY, null, true, disabled.version());
        assertThat(enabled.value().translations()).isEqualTo(translated.value().translations());
        assertThat(events).containsExactly(I18nChangedEvent.allLocales(KEY, disabled.version()),
                I18nChangedEvent.allLocales(KEY, enabled.version()));
    }

    @Test
    void savesTranslationsUsingOneAggregateVersionAndPreservesOtherLocales() {
        var initial = service.createMessage(KEY, null);
        events.clear();
        var en = service.saveTranslation(KEY, "EN-us", "Stock {0}", initial.version());
        var zh = service.saveTranslation(KEY, "zh-CN", "库存 {0}", en.version());
        var updated = service.saveTranslation(KEY, "en-US", "Warehouse {0}", zh.version());
        assertThat(updated.value().translations()).containsExactly(
                new I18nTranslation(KEY, "en-US", "Warehouse {0}"),
                new I18nTranslation(KEY, "zh-CN", "库存 {0}"));
        assertThat(events).containsExactly(I18nChangedEvent.locale(KEY, en.version(), "en-US"),
                I18nChangedEvent.allLocales(KEY, zh.version()),
                I18nChangedEvent.locale(KEY, updated.version(), "en-US"));
    }

    @Test
    void rejectsStaleVersionEvenForFirstTranslationInAnotherLocale() {
        var initial = service.createMessage(KEY, null);
        var first = service.saveTranslation(KEY, "en-US", "Stock", initial.version());
        events.clear();
        assertFailure("stale_version", I18nFailure.Kind.CONFLICT,
                () -> service.saveTranslation(KEY, "zh-CN", "库存", initial.version()));
        assertFailure("stale_version", I18nFailure.Kind.CONFLICT,
                () -> service.updateMessage(KEY, "stale", false, initial.version()));
        assertThat(service.message(KEY)).isEqualTo(first);
        assertThat(events).isEmpty();
    }

    @Test
    void rejectsPlaceholderMismatchWithoutWritingOrNotifying() {
        var initial = service.createMessage(KEY, null);
        var first = service.saveTranslation(KEY, "en-US", "Stock {0}", initial.version());
        events.clear();
        assertFailure("placeholder_mismatch", I18nFailure.Kind.CONFLICT,
                () -> service.saveTranslation(KEY, "zh-CN", "库存 {0} {1}", first.version()));
        assertThat(service.message(KEY)).isEqualTo(first);
        assertThat(events).isEmpty();
    }

    @Test
    void noOpStillAdvancesVersionButDoesNotInvalidateBundle() {
        var initial = service.createMessage(KEY, null);
        var first = service.saveTranslation(KEY, "en-US", "Stock", initial.version());
        events.clear();
        var same = service.saveTranslation(KEY, "en-US", "Stock", first.version());
        assertThat(same.version()).isGreaterThan(first.version());
        assertThat(same.value()).isEqualTo(first.value());
        assertThat(events).isEmpty();
    }

    @Test
    void editingDisabledMessageDoesNotNotifyUntilEnabled() {
        var initial = service.createMessage(KEY, null, false);
        var saved = service.saveTranslation(KEY, "en-US", "Stock", initial.version());
        assertThat(events).isEmpty();
        var enabled = service.updateMessage(KEY, null, true, saved.version());
        assertThat(events).containsExactly(I18nChangedEvent.allLocales(KEY, enabled.version()));
    }

    @Test
    void duplicateTranslationIsAnAdvisoryHintNotAWriteConstraint() {
        var first = service.createMessage(KEY, null);
        var other = service.createMessage("wms.other", null, false);
        service.saveTranslation(KEY, "en-US", "Stock", first.version());
        service.saveTranslation("wms.other", "en-US", "Stock", other.version());
        assertThat(service.duplicateMessageKeys(KEY, "EN-us", "Stock")).containsExactly("wms.other");
        assertThat(service.duplicateMessageKeys(KEY, "EN-us", " Stock ")).isEmpty();
        assertThat(service.duplicateMessageKeys(KEY, "zh-CN", "Stock")).isEmpty();
    }

    @Test
    void mapsMissingMessageToStableFailure() {
        assertFailure("message_not_found", I18nFailure.Kind.NOT_FOUND, () -> service.message(KEY));
        assertFailure("message_not_found", I18nFailure.Kind.NOT_FOUND,
                () -> service.saveTranslation(KEY, "en-US", "Stock", 0));
        assertFailure("message_not_found", I18nFailure.Kind.NOT_FOUND,
                () -> service.updateMessage(KEY, null, true, 0));
        assertFailure("message_not_found", I18nFailure.Kind.NOT_FOUND,
                () -> service.duplicateMessageKeys(KEY, "en-US", "Stock"));
    }

    @Test
    void mapsAtomicStoreRejectionsOutsideTransaction() {
        for (var reason : I18nStoreWriteException.Reason.values()) {
            var store = mock(I18nManagementStore.class);
            var aggregate = new I18nMessageAggregate(new I18nMessage(KEY, null), List.of());
            when(store.findAggregate(KEY)).thenReturn(Optional.of(new Versioned<>(aggregate, 0)));
            when(store.replace(any(), eq(0L))).thenThrow(new I18nStoreWriteException(reason));
            var adapter = new InMemoryI18nUnitOfWork() {
                @Override
                protected I18nManagementStore managementStore(I18nManagementStore ignored) {
                    return store;
                }
            };
            var failing = new I18nManagementService(adapter, new LocalBaseLocalePolicy("zh-CN"), events::add);
            String suffix = switch (reason) {
                case DUPLICATE_KEY -> "message_key_conflict";
                case NOT_FOUND -> "message_not_found";
                case VERSION_CONFLICT -> "stale_version";
                case VERSION_EXHAUSTED -> "version_exhausted";
            };
            assertFailure(suffix, reason == I18nStoreWriteException.Reason.NOT_FOUND
                            ? I18nFailure.Kind.NOT_FOUND : I18nFailure.Kind.CONFLICT,
                    () -> failing.updateMessage(KEY, null, false, 0));
        }
        assertThat(events).isEmpty();
    }

    @Test
    void commitFailureAndOuterRollbackNeverNotify() {
        var failure = new IllegalStateException("commit failure");
        raw.failNextCommit(failure);
        assertThatThrownBy(() -> service.createMessage(KEY, null)).isSameAs(failure);
        assertThat(service.messages()).isEmpty();
        assertThat(events).isEmpty();
        var outer = new ValidatedI18nUnitOfWork(raw);
        assertThatThrownBy(() -> outer.writeManagement(tx -> {
            service.createMessage(KEY, null);
            assertThat(events).isEmpty();
            throw failure;
        })).isSameAs(failure);
        assertThat(service.messages()).isEmpty();
        assertThat(events).isEmpty();
    }

    @Test
    void publisherObservesCommittedStateAndFailureDoesNotUndoCommit() {
        var failure = new IllegalStateException("publisher unavailable");
        var failingPublisher = new I18nManagementService(raw, new LocalBaseLocalePolicy("zh-CN"), event -> {
            assertThat(service.message(event.messageKey()).version()).isEqualTo(event.version());
            throw failure;
        });
        var saved = failingPublisher.createMessage(KEY, null);
        assertThat(service.message(KEY)).isEqualTo(saved);
        assertThat(raw.notificationFailures()).containsExactly(failure);
    }

    @Test
    void invalidInputAndBrokenLocalePolicyDoNotMutateState() {
        var initial = service.createMessage(KEY, null);
        events.clear();
        assertThatIllegalArgumentException().isThrownBy(() -> service.saveTranslation(KEY, "en-US", "{name}", initial.version()));
        assertThatIllegalArgumentException().isThrownBy(() -> service.updateMessage(KEY, null, true, -1));
        var policy = mock(I18nLocalePolicy.class);
        when(policy.requireLocale("en-US")).thenReturn("EN-us");
        var broken = new I18nManagementService(raw, policy, events::add);
        assertThatThrownBy(() -> broken.saveTranslation(KEY, "en-US", "Stock", initial.version()))
                .isInstanceOf(IllegalStateException.class);
        when(policy.requireLocale("en-US")).thenReturn("zh-CN");
        assertThatThrownBy(() -> broken.saveTranslation(KEY, "en-US", "Stock", initial.version()))
                .isInstanceOf(IllegalStateException.class);
        assertThatIllegalArgumentException().isThrownBy(() -> broken.saveTranslation(KEY, "en-US-!", "Stock", initial.version()));
        assertThat(service.message(KEY)).isEqualTo(initial);
        assertThat(events).isEmpty();
    }

    @Test
    void resolverReadsCommittedManagementStateThroughSameUnitOfWork() {
        var resolver = new StoreI18nMessageResolver(raw, new LocalBaseLocalePolicy("zh-CN"));
        assertThat(resolver.resolve(KEY, Locale.US)).isEqualTo(KEY);
        var initial = service.createMessage(KEY, null);
        var translated = service.saveTranslation(KEY, "zh-CN", "库存 {0}", initial.version());
        assertThat(resolver.resolve(KEY, Locale.US, "A")).isEqualTo("库存 A");
        service.updateMessage(KEY, null, false, translated.version());
        assertThat(resolver.resolve(KEY, Locale.US)).isEqualTo(KEY);
    }

    @Test
    void parentLanguageChangesInvalidateAllPotentialDescendantBundles() {
        var created = service.createMessage(KEY, null);
        events.clear();
        var en = service.saveTranslation(KEY, "en", "Stock", created.version());
        var zh = service.saveTranslation(KEY, "zh", "库存", en.version());
        assertThat(events).containsExactly(I18nChangedEvent.allLocales(KEY, en.version()),
                I18nChangedEvent.allLocales(KEY, zh.version()));
    }

    private static void assertFailure(String suffix, I18nFailure.Kind kind,
                                      org.assertj.core.api.ThrowableAssert.ThrowingCallable action) {
        assertThatThrownBy(action).isInstanceOfSatisfying(I18nFailure.class, failure -> {
            assertThat(failure.kind()).isEqualTo(kind);
            assertThat(failure.code()).isEqualTo("framework.i18n." + suffix);
        });
    }
}
