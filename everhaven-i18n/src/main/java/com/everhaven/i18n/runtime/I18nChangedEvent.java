package com.everhaven.i18n.runtime;

import com.everhaven.i18n.validation.I18nRules;

import java.util.Objects;

/**
 * 单个 Owner 的 Bundle 失效信号，不携带译文内容。
 * 版本用于诊断，不保证不同消息间或不同事务间的全局顺序。
 * 基础语言及其父级、语言/脚本级译文变更使用 ALL_LOCALES，避免遗漏回退依赖。
 */
public record I18nChangedEvent(String messageKey, long version, Scope scope, String localeCode) {
    public enum Scope { ALL_LOCALES, LOCALE }

    public I18nChangedEvent {
        messageKey = I18nRules.messageKey(messageKey);
        version = I18nRules.version(version);
        Objects.requireNonNull(scope, "scope 不能为空");
        if (scope == Scope.ALL_LOCALES) {
            if (localeCode != null) throw new IllegalArgumentException("全部语言事件不得携带 localeCode");
        } else {
            localeCode = I18nRules.localeCode(localeCode);
        }
    }

    public static I18nChangedEvent allLocales(String messageKey, long version) {
        return new I18nChangedEvent(messageKey, version, Scope.ALL_LOCALES, null);
    }

    public static I18nChangedEvent locale(String messageKey, long version, String localeCode) {
        return new I18nChangedEvent(messageKey, version, Scope.LOCALE, localeCode);
    }
}
