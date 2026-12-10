package com.everhaven.i18n.runtime;

import com.everhaven.i18n.validation.I18nRules;

/**
 * 固定基础语言的本地策略。
 * <p>仅验证语言标签格式，不读取远程支持语言列表。构造后不可变、线程安全。</p>
 *
 * @param baseLocale 已规范化的基础语言标签
 */
public record LocalBaseLocalePolicy(String baseLocale) implements I18nLocalePolicy {
    /**
     * 构造本地语言策略并规范化基础语言。
     *
     * @param baseLocale 基础语言标签
     * @throws IllegalArgumentException 基础语言非法
     */
    public LocalBaseLocalePolicy(String baseLocale) {
        this.baseLocale = I18nRules.localeCode(baseLocale);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String requireLocale(String localeCode) {
        return I18nRules.localeCode(localeCode);
    }

    /**
     * {@inheritDoc}
     *
     * <p>空或非法请求回退基础语言；合法语言不依赖远程支持列表。</p>
     */
    @Override
    public String effectiveLocale(String requestedLocale) {
        try {
            return requireLocale(requestedLocale);
        } catch (IllegalArgumentException exception) {
            return baseLocale;
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String baseLocale() {
        return baseLocale;
    }
}
