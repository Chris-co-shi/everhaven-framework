package com.everhaven.i18n.model;

import com.everhaven.i18n.validation.I18nRules;

/**
 * 国际化消息定义，不包含宿主的持久化主键或审计字段。
 *
 * <p>消息以当前 Owner 内唯一且不可变的 {@code messageKey} 标识。
 * 上下文用于辅助理解和翻译；启停状态决定消息是否参与运行时解析。</p>
 *
 * @param messageKey 当前 Owner 内唯一且不可变的消息键
 * @param context 翻译上下文，用于说明消息的业务含义和使用场景
 * @param enabled 是否参与运行时消息解析和 Bundle 构建
 */
public record I18nMessage(
        String messageKey,
        String context,
        boolean enabled) {

    public I18nMessage {
        messageKey = I18nRules.messageKey(messageKey);
        context = I18nRules.context(context);
    }

    public I18nMessage(String messageKey, String context) {
        this(messageKey, context, true);
    }
}
