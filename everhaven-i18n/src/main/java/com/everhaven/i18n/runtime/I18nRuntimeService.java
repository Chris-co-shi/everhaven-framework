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

/**
 * 在同一一致性读取视图中构建当前 Owner 的运行时译文包。
 * <p>批量获取启用消息及候选译文，各消息独立回退，不进行参数插值或缓存。</p>
 */
public final class I18nRuntimeService {
    private final I18nUnitOfWork work;
    private final I18nLocalePolicy locales;

    /**
     * 创建运行时服务。
     *
     * @param work 宿主工作单元
     * @param locales 语言选择策略
     * @throws NullPointerException 任一依赖为空引用
     */
    public I18nRuntimeService(I18nUnitOfWork work, I18nLocalePolicy locales) {
        this.work = new ValidatedI18nUnitOfWork(work);
        this.locales = Objects.requireNonNull(locales, "locales 不能为空");
    }

    /**
     * 构建不可变译文包，保留原始模板供客户端插值。
     *
     * @param requestedLocale 原始请求语言，可为空或非法
     * @return 当前 Owner 的运行时译文包
     * @throws IllegalStateException 语言策略返回非法结果
     */
    public I18nBundle load(String requestedLocale) {
        return work.readRuntime(store -> loadInView(store, requestedLocale));
    }

    /**
     * 在当前读取视图内批量组装译文包。
     *
     * @param store 当前工作单元内的只读存储
     * @param requestedLocale 原始请求语言
     * @return 不可变译文包
     */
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
