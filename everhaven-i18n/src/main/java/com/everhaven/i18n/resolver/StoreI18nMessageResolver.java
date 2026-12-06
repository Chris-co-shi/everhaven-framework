package com.everhaven.i18n.resolver;

import com.everhaven.core.i18n.I18nMessageResolver;
import com.everhaven.i18n.format.I18nMessageFormatter;
import com.everhaven.i18n.model.I18nMessage;
import com.everhaven.i18n.runtime.I18nFallbackPolicy;
import com.everhaven.i18n.runtime.I18nLocalePolicy;
import com.everhaven.i18n.store.I18nReadStore;
import com.everhaven.i18n.transaction.I18nUnitOfWork;
import com.everhaven.i18n.transaction.ValidatedI18nUnitOfWork;
import com.everhaven.i18n.validation.I18nRules;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Single-key resolution within a consistent runtime read view. No prefix-based routing or cache.
 * Missing or disabled messages return the original key; access and contract failures propagate.
 */
public final class StoreI18nMessageResolver implements I18nMessageResolver {
    private final I18nUnitOfWork work;
    private final I18nLocalePolicy locales;

    public StoreI18nMessageResolver(I18nUnitOfWork work, I18nLocalePolicy locales) {
        this.work = new ValidatedI18nUnitOfWork(work);
        this.locales = Objects.requireNonNull(locales, "locales 不能为空");
    }

    @Override
    public String resolve(String messageKey, Locale locale, Object... args) {
        String key = I18nRules.messageKey(messageKey);
        Objects.requireNonNull(args, "args 不能为空");
        return work.readRuntime(store -> resolveInView(store, key, messageKey, locale, args));
    }

    private String resolveInView(I18nReadStore store, String key, String originalKey, Locale locale, Object[] args) {
        if (store.findMessage(key).filter(I18nMessage::enabled).isEmpty()) return originalKey;

        var selection = I18nFallbackPolicy.select(locales, locale == null ? null : locale.toLanguageTag());
        var translations = new HashMap<String, String>();
        for (var translation : store.findTranslations(List.of(key), selection.candidates())) {
            translations.put(translation.localeCode(), translation.messageText());
        }
        return selection.findText(translations::get)
                .map(pattern -> I18nMessageFormatter.format(pattern,
                        Locale.forLanguageTag(selection.effectiveLocale()), args))
                .orElse(originalKey);
    }
}
