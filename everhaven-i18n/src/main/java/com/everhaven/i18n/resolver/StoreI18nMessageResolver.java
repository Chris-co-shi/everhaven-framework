package com.everhaven.i18n.resolver;

import com.everhaven.core.i18n.I18nMessageResolver;
import com.everhaven.i18n.model.I18nMessage;
import com.everhaven.i18n.model.I18nTranslation;
import com.everhaven.i18n.runtime.I18nLocalePolicy;
import com.everhaven.i18n.store.I18nReadStore;
import com.everhaven.i18n.transaction.I18nUnitOfWork;
import com.everhaven.i18n.transaction.ValidatedI18nUnitOfWork;
import com.everhaven.i18n.validation.I18nRules;

import java.text.MessageFormat;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * 基于一致性读取工作单元的国际化消息解析器。
 * 按有效语言、基础语言、原始消息键回退；不按前缀切换来源。
 * 存储失败和契约违规直接传播。线程安全依赖宿主工作单元与 Locale 策略。
 */
public final class StoreI18nMessageResolver implements I18nMessageResolver {
    private final I18nUnitOfWork work;
    private final I18nLocalePolicy locales;

    public StoreI18nMessageResolver(I18nUnitOfWork work, I18nLocalePolicy locales) {
        this.work = new ValidatedI18nUnitOfWork(work);
        this.locales = Objects.requireNonNull(locales, "locales 不能为空");
    }

    /** {@inheritDoc} */
    @Override
    public String resolve(String messageKey, Locale locale, Object... args) {
        String key = I18nRules.messageKey(messageKey);
        Objects.requireNonNull(args, "args 不能为空");
        return work.readRuntime(store -> resolveInView(store, key, messageKey, locale, args));
    }

    private String resolveInView(I18nReadStore store, String key, String messageKey, Locale locale, Object[] args) {
        if (store.findMessage(key).filter(I18nMessage::enabled).isEmpty()) {
            return messageKey;
        }

        String effective = checkedLocale("effectiveLocale",
                locales.effectiveLocale(locale == null ? null : locale.toLanguageTag()));
        String base = checkedLocale("baseLocale", locales.baseLocale());

        List<I18nTranslation> translations = store.findTranslations(List.of(key),
                effective.equals(base) ? List.of(base) : List.of(effective, base));

        String pattern = translations.stream()
                .filter(item -> item.localeCode().equals(effective))
                .map(I18nTranslation::messageText)
                .findFirst()
                .orElseGet(() -> translations.stream()
                        .filter(item -> item.localeCode().equals(base))
                        .map(I18nTranslation::messageText)
                        .findFirst()
                        .orElse(null));

        if (pattern == null) {
            return messageKey;
        }
        if (args.length == 0) {
            return pattern;
        }
        return new MessageFormat(pattern.replace("'", "''"),
                Locale.forLanguageTag(effective)).format(args);
    }

    private static String checkedLocale(String method, String value) {
        try {
            if (I18nRules.localeCode(value).equals(value)) {
                return value;
            }
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException("I18nLocalePolicy." + method + " 返回非法语言", exception);
        }
        throw new IllegalStateException("I18nLocalePolicy." + method + " 返回未规范化语言");
    }
}
