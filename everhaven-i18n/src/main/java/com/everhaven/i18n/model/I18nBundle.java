package com.everhaven.i18n.model;

import com.everhaven.i18n.validation.I18nRules;

import java.util.Map;
import java.util.Collections;
import java.util.TreeMap;

/**
 * 当前 Owner 的不可变扁平译文快照，不包含持久化或审计字段。
 *
 * @param requestedLocale 原始请求语言，可为空或非法（用于保留回退前信息）
 * @param effectiveLocale 规范化且合法的实际语言
 * @param messages 规范化消息键与非空展示文本的映射，按 Key 排序，可为空集合
 */
public record I18nBundle(String requestedLocale, String effectiveLocale,
                         Map<String, String> messages) {
    public I18nBundle {
        effectiveLocale = I18nRules.localeCode(effectiveLocale);
        messages = Map.copyOf(messages);
        messages.forEach((key, text) -> {
            if (!key.equals(I18nRules.messageKey(key))) {
                throw new IllegalArgumentException("Bundle messageKey 必须已规范化");
            }
            if (text.isBlank()) {
                throw new IllegalArgumentException("Bundle messageText 不能为空");
            }
        });
        messages = Collections.unmodifiableMap(new TreeMap<>(messages));
    }
}
