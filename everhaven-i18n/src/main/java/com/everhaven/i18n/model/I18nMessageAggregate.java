package com.everhaven.i18n.model;

import com.everhaven.i18n.validation.I18nRules;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * 单个消息及其全部译文的一致性边界，不包含持久化主键或版本。
 *
 * @param message 消息定义，不可为空
 * @param translations 全部译文，可为空集合；按 Locale 排序的不可变快照
 */
public record I18nMessageAggregate(I18nMessage message, List<I18nTranslation> translations) {
    /**
     * 构造完整的消息聚合，验证译文归属、语言唯一性及跨语言占位符一致性。
     *
     * @param message 消息定义
     * @param translations 全部译文，允许空列表
     * @throws NullPointerException 消息、列表或元素为空引用
     * @throws IllegalArgumentException 译文归属、语言唯一性或占位符集合违反约束
     */
    public I18nMessageAggregate {
        Objects.requireNonNull(message, "message 不能为空");
        translations = List.copyOf(translations);

        Set<String> locales = new HashSet<>();
        Set<Integer> expectedPositions = null;
        for (var translation : translations) {
            if (!message.messageKey().equals(translation.messageKey())) {
                throw new IllegalArgumentException("译文必须属于当前消息");
            }
            if (!locales.add(translation.localeCode())) {
                throw new IllegalArgumentException("同一消息的 Locale 不得重复");
            }
            var positions = I18nRules.placeholders(translation.messageText());
            if (expectedPositions == null) {
                expectedPositions = positions;
            } else if (!expectedPositions.equals(positions)) {
                throw new IllegalArgumentException("同一消息的译文占位符集合必须一致");
            }
        }
        translations = translations.stream()
                .sorted(Comparator.comparing(I18nTranslation::localeCode))
                .toList();
    }
}
