package com.everhaven.i18n.runtime;

import com.everhaven.i18n.validation.I18nRules;

import java.util.Objects;

/**
 * 单个 Owner 的译文包失效信号，不携带译文内容。
 * <p>版本用于诊断，不承诺全局顺序。基础语言及其父级、语言或文字体系级译文变化
 * 需要使全部语言失效。</p>
 *
 * @param messageKey 发生变化的消息键
 * @param version 变更后的聚合版本
 * @param scope 失效范围
 * @param localeCode 单语言失效时的语言标签，全语言失效时为空引用
 */
public record I18nChangedEvent(String messageKey, long version, Scope scope, String localeCode) {
    /**
     * 译文包失效范围；区分全部语言与指定语言。
     */
    public enum Scope { ALL_LOCALES, LOCALE }

    /**
     * 构造并校验事件的身份、版本与失效范围。
     *
     * @param messageKey 稳定消息键
     * @param version 聚合版本
     * @param scope 失效范围
     * @param localeCode 受影响的语言
     * @throws NullPointerException 失效范围为空引用
     * @throws IllegalArgumentException 事件字段或范围组合非法
     */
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

    /**
     * 创建全语言失效事件。
     *
     * @param messageKey 稳定消息键
     * @param version 聚合版本
     * @return 全语言失效事件
     * @throws IllegalArgumentException 消息键或版本非法
     */
    public static I18nChangedEvent allLocales(String messageKey, long version) {
        return new I18nChangedEvent(messageKey, version, Scope.ALL_LOCALES, null);
    }

    /**
     * 创建指定语言失效事件。
     *
     * @param messageKey 稳定消息键
     * @param version 聚合版本
     * @param localeCode 受影响语言标签
     * @return 指定语言失效事件
     * @throws IllegalArgumentException 消息键、版本或语言非法
     */
    public static I18nChangedEvent locale(String messageKey, long version, String localeCode) {
        return new I18nChangedEvent(messageKey, version, Scope.LOCALE, localeCode);
    }
}
