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
 * 基于宿主一致性读取视图的业务消息解析器。
 * <p>不按消息键前缀切换来源，不缓存译文。缺失或停用消息返回原始键；
 * 存储故障、工作单元或存储契约违规直接传播。线程安全依赖宿主策略及适配器。</p>
 */
public final class StoreI18nMessageResolver implements I18nMessageResolver {
    private final I18nUnitOfWork work;
    private final I18nLocalePolicy locales;

    /**
     * 创建解析器并包装宿主工作单元的契约防御层。
     *
     * @param work 宿主提供的工作单元
     * @param locales 语言选择策略
     * @throws NullPointerException 任一依赖为空引用
     */
    public StoreI18nMessageResolver(I18nUnitOfWork work, I18nLocalePolicy locales) {
        this.work = new ValidatedI18nUnitOfWork(work);
        this.locales = Objects.requireNonNull(locales, "locales 不能为空");
    }

    /**
     * {@inheritDoc}
     *
     * @param messageKey 稳定消息键
     * @param locale 请求语言，可为空引用
     * @param args 数字位置参数
     * @return 解析结果或原始消息键
     * @throws IllegalArgumentException 消息键非法
     * @throws NullPointerException 参数数组为空引用
     */
    @Override
    public String resolve(String messageKey, Locale locale, Object... args) {
        String key = I18nRules.messageKey(messageKey);
        Objects.requireNonNull(args, "args 不能为空");
        return work.readRuntime(store -> resolveInView(store, key, messageKey, locale, args));
    }

    /**
     * 在同一读取视图中查询消息及候选译文。
     *
     * @param store 当前工作单元内的只读存储
     * @param key 规范化消息键
     * @param originalKey 原始消息键
     * @param locale 请求语言
     * @param args 格式化参数
     * @return 解析结果或原始消息键
     */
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
