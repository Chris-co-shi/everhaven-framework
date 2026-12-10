package com.everhaven.i18n.runtime;

import com.everhaven.i18n.management.I18nManagementService;
import com.everhaven.i18n.model.I18nMessage;
import com.everhaven.i18n.model.I18nTranslation;
import com.everhaven.i18n.resolver.StoreI18nMessageResolver;
import com.everhaven.i18n.store.I18nReadStore;
import com.everhaven.i18n.store.I18nStoreContractException;
import com.everhaven.i18n.support.InMemoryI18nUnitOfWork;
import com.everhaven.i18n.support.ReadOnlyTestUnitOfWork;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 验证运行时译文包的批量读取、逐键回退、模板保留、契约失败及管理写入后的可见性。
 */
class I18nRuntimeServiceTest {
    private final LocalBaseLocalePolicy locales = new LocalBaseLocalePolicy("zh-CN");
    private I18nReadStore store;
    private I18nRuntimeService service;

    @BeforeEach
    void setUp() {
        store = mock(I18nReadStore.class);
        service = new I18nRuntimeService(new ReadOnlyTestUnitOfWork(store), locales);
    }

    @Test
    void loadsAllKeysInOneBatchWithIndependentFallbackAndRawTemplates() {
        var keys = List.of("wms.exact", "wms.parent", "wms.base", "wms.missing");
        when(store.findEnabledMessages()).thenReturn(keys.stream().map(key -> new I18nMessage(key, null)).toList());
        var candidates = List.of("en-GB", "en", "zh-CN", "zh");
        when(store.findTranslations(keys, candidates)).thenReturn(List.of(
                new I18nTranslation("wms.exact", "en", "Generic"),
                new I18nTranslation("wms.parent", "zh-CN", "基础"),
                new I18nTranslation("wms.exact", "en-GB", " Exact {0} "),
                new I18nTranslation("wms.parent", "en", "Parent"),
                new I18nTranslation("wms.base", "zh", "中文")));
        var bundle = service.load("EN-gb");
        assertThat(bundle.requestedLocale()).isEqualTo("EN-gb");
        assertThat(bundle.effectiveLocale()).isEqualTo("en-GB");
        assertThat(bundle.messages()).containsExactlyInAnyOrderEntriesOf(Map.of(
                "wms.exact", " Exact {0} ", "wms.parent", "Parent",
                "wms.base", "中文", "wms.missing", "wms.missing"));
        assertThat(bundle.messages().keySet()).containsExactly("wms.base", "wms.exact", "wms.missing", "wms.parent");
        verify(store).findEnabledMessages();
        verify(store).findTranslations(keys, candidates);
        verifyNoMoreInteractions(store);
    }

    @Test
    void emptyOwnerDoesNotQueryTranslationsAndRetainsInvalidRequest() {
        when(store.findEnabledMessages()).thenReturn(List.of());
        var bundle = service.load("en_US");
        assertThat(bundle.effectiveLocale()).isEqualTo("zh-CN");
        assertThat(bundle.requestedLocale()).isEqualTo("en_US");
        assertThat(bundle.messages()).isEmpty();
        verify(store).findEnabledMessages();
        verifyNoMoreInteractions(store);
    }

    @Test
    void rejectsOutOfScopeAndDisabledStoreResults() {
        when(store.findEnabledMessages()).thenReturn(List.of(new I18nMessage("wms.key", null)));
        when(store.findTranslations(List.of("wms.key"), List.of("en-US", "en", "zh-CN", "zh")))
                .thenReturn(List.of(new I18nTranslation("other.key", "en-US", "Wrong")));
        assertThatThrownBy(() -> service.load("en-US")).isInstanceOf(I18nStoreContractException.class);
        when(store.findEnabledMessages()).thenReturn(List.of(new I18nMessage("wms.key", null, false)));
        assertThatThrownBy(() -> service.load("en-US")).isInstanceOf(I18nStoreContractException.class);
    }

    @Test
    void propagatesStoreFailure() {
        var failure = new IllegalStateException("store unavailable");
        when(store.findEnabledMessages()).thenThrow(failure);
        assertThatThrownBy(() -> service.load("en-US")).isSameAs(failure);
    }

    @Test
    void bundleAndResolverAgreeWithCommittedManagementState() {
        var work = new InMemoryI18nUnitOfWork();
        var management = new I18nManagementService(work, locales, ignored -> {});
        var runtime = new I18nRuntimeService(work, locales);
        var resolver = new StoreI18nMessageResolver(work, locales);
        var created = management.createMessage("wms.title", null);
        var translated = management.saveTranslation("wms.title", "en", "Stock {0}", created.version());
        assertThat(runtime.load("en-GB").messages()).containsEntry("wms.title", "Stock {0}");
        assertThat(resolver.resolve("wms.title", Locale.UK)).isEqualTo("Stock {0}");
        management.updateMessage("wms.title", null, false, translated.version());
        assertThat(runtime.load("en-GB").messages()).isEmpty();
        assertThat(resolver.resolve("wms.title", Locale.UK)).isEqualTo("wms.title");
    }
}
