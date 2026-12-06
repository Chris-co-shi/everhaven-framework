package com.everhaven.i18n.model;

import com.everhaven.i18n.validation.I18nRules;

/**
 * 当前 Owner 内以稳定消息键标识的国际化消息定义。
 *
 * @param messageKey 规范化的唯一、不可变消息键
 * @param context 可空的翻译上下文
 * @param enabled 是否参与运行时解析和 Bundle 构建
 */
public record I18nMessage(String messageKey, String context, boolean enabled) {
    public I18nMessage {
        messageKey = I18nRules.messageKey(messageKey);
        context = I18nRules.context(context);
    }

    /**
     * 宿主明确不管理启停状态时，默认启用。
     * 已有状态字段却读取到 null 属于宿主映射错误，不应使用此构造器掩盖。
     */
    public I18nMessage(String messageKey, String context) {
        this(messageKey, context, true);
    }
}
