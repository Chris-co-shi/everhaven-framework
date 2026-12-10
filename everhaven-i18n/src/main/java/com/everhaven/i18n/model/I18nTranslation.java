package com.everhaven.i18n.model;

import com.everhaven.i18n.validation.I18nRules;

/**
 * 由当前 Owner 内的消息键与语言标签唯一标识的译文。
 * 构造时校验单条译文；跨语言占位符一致性由 I18nMessageAggregate 维护。
 *
 * @param messageKey 所属消息的稳定键
 * @param localeCode 规范化语言标签
 * @param messageText 非空纯文本，可包含数字位置占位符
 */
public record I18nTranslation(String messageKey, String localeCode, String messageText) {
    /**
     * 构造译文，规范化身份并验证原始文本与占位符。
     *
     * @param messageKey 所属消息键
     * @param localeCode 语言标签
     * @param messageText 原始译文模板，保留首尾空格
     * @throws IllegalArgumentException 身份、文本或占位符非法
     */
    public I18nTranslation {
        messageKey = I18nRules.messageKey(messageKey);
        localeCode = I18nRules.localeCode(localeCode);
        messageText = I18nRules.translationText(messageText);
        I18nRules.placeholders(messageText);
    }
}
