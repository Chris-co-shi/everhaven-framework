package com.everhaven.i18n.resolver;

import com.everhaven.core.i18n.I18nMessageResolver;
import com.everhaven.i18n.model.I18nMessage;
import com.everhaven.i18n.model.I18nTranslation;
import com.everhaven.i18n.runtime.I18nLocalePolicy;
import com.everhaven.i18n.store.I18nStore;
import lombok.RequiredArgsConstructor;

import java.text.MessageFormat;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * 业务错误的单条精确 Key 查询解析器。
 *
 * <p>Owner 已由本地 Store 确定，完整 Key 不再拆分或推断 namespace。Framework 技术错误继续走
 * classpath；单条业务错误只查询目标消息和至多两种 Locale 译文，数据库故障向上暴露。</p>
 */
@RequiredArgsConstructor
public final class StoreI18nMessageResolver implements I18nMessageResolver {
    private final I18nStore store;
    private final I18nLocalePolicy locales;
//    private final I18nMessageResolver frameworkResolver;



    /**
     * 解析服务端错误消息。
     *
     * <p>Framework 技术错误使用 classpath 资源，不访问数据库；
     * 业务错误使用当前 Owner 的 I18nStore，依次回退到基础语言和稳定 Key。
     * 数据库故障直接传播，不伪装为译文缺失。</p>
     *
     * @param messageKey 稳定消息键
     * @param locale 请求语言，可为空
     * @param args 位置占位符参数，不允许为 null
     * @return 本地化文案；找不到时返回原始消息键
     */
    @Override
    public String resolve(String messageKey, Locale locale, Object... args) {
        if (messageKey == null || messageKey.isBlank()) {
            throw new IllegalArgumentException("messageKey 不能为空");
        }
        Objects.requireNonNull(args, "args 不能为空");
//        // Framework 技术错误独立解析，不依赖业务数据库。
//        if (messageKey.startsWith("framework.")) {
//            return frameworkResolver.resolve(messageKey, locale, args);
//        }
        I18nMessage message = store.message(messageKey);
        if (message == null || !message.enabled()) {
            return messageKey;
        }

        String effective = locales.effectiveLocale(
                locale == null ? null : locale.toLanguageTag());
        String base = locales.baseLocale();

        // 只查询目标语言及基础语言，避免逐语言或逐 Key 查询。
        List<I18nTranslation> translations = store.translations(
                List.of(message.id()),
                effective.equals(base) ? List.of(base) : List.of(effective, base));

        // 优先目标语言，缺失时使用基础语言。
        String pattern = translations.stream()
                .filter(item -> item.localeCode().equals(effective))
                .map(I18nTranslation::messageText)
                .findFirst()
                .orElseGet(() -> translations.stream()
                        .filter(item -> item.localeCode().equals(base))
                        .map(I18nTranslation::messageText)
                        .findFirst()
                        .orElse(null));

        // 没有可用译文，直接返回稳定 Key。
        if (pattern == null) {
            return messageKey;
        }

        // 无参数时保留原始文本，不进行 MessageFormat 解析。
        if (args.length == 0) {
            return pattern;
        }

        // 数据库译文采用普通文本语义，单引号不是格式化控制符。
        String escaped = pattern.replace("'", "''");
        return new MessageFormat(
                escaped, Locale.forLanguageTag(effective)).format(args);
    }

}
