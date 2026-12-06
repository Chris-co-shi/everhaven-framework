package com.everhaven.i18n.runtime;

import com.everhaven.i18n.model.I18nBundle;
import com.everhaven.i18n.model.I18nMessage;
import com.everhaven.i18n.store.I18nReadStore;
import com.everhaven.i18n.transaction.I18nUnitOfWork;
import com.everhaven.i18n.transaction.ValidatedI18nUnitOfWork;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/** Builds an immutable Owner bundle within a single consistent runtime read view. */
public final class I18nRuntimeService {
    private final I18nUnitOfWork work;
    private final I18nLocalePolicy locales;

    public I18nRuntimeService(I18nUnitOfWork work, I18nLocalePolicy locales) {
        this.work = new ValidatedI18nUnitOfWork(work);
        this.locales = Objects.requireNonNull(locales, "locales 不能为空");
    }

    /** Templates remain unformatted for client-side interpolation. */
    public I18nBundle load(String requestedLocale) {
        return work.readRuntime(store -> loadInView(store, requestedLocale));
    }

    private I18nBundle loadInView(I18nReadStore store, String requestedLocale) {
        var selection = I18nFallbackPolicy.select(locales, requestedLocale);
        var messages = store.findEnabledMessages();
        var keys = messages.stream().map(I18nMessage::messageKey).toList();
        if (keys.isEmpty()) return new I18nBundle(requestedLocale, selection.effectiveLocale(), Map.of());

        Map<String, Map<String, String>> translations = new HashMap<>();
        for (var translation : store.findTranslations(keys, selection.candidates())) {
            translations.computeIfAbsent(translation.messageKey(), ignored -> new HashMap<>())
                    .put(translation.localeCode(), translation.messageText());
        }
        var bundle = new TreeMap<String, String>();
        for (String key : keys) {
            var localized = translations.getOrDefault(key, Map.of());
            bundle.put(key, selection.findText(localized::get).orElse(key));
        }
        return new I18nBundle(requestedLocale, selection.effectiveLocale(), bundle);
    }
}
