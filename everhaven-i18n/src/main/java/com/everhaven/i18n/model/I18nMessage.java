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
    /**
     * 构造消息并规范化消息键与翻译上下文。
     *
     * @param messageKey 稳定消息键
     * @param context 可空翻译上下文
     * @param enabled 是否启用
     * @throws IllegalArgumentException 消息键或上下文非法
     */
    public I18nMessage {
        messageKey = I18nRules.messageKey(messageKey);
        context = I18nRules.context(context);
    }

    /**
     * 构造默认启用的消息。
     * <p>仅适用于宿主明确不管理启停状态的场景，不用于掩盖状态字段缺失。</p>
     *
     * @param messageKey 稳定消息键
     * @param context 可空翻译上下文
     * @throws IllegalArgumentException 消息键或上下文非法
     */
    public I18nMessage(String messageKey, String context) {
        this(messageKey, context, true);
    }
}
