package com.everhaven.i18n.model;

/**
 * 指定消息在指定语言下的纯文本译文。
 *
 * <p>目标领域身份由消息键和规范化的语言标签共同确定，
 * 不需要独立的持久化主键。当前 {@code messageKey} 字段名称仍待与消息键语义对齐；
 * 译文内容不包含编辑版本或审计时间。</p>
 *
 * @param messageKey 所属消息的标识；目标语义为当前 Owner 内的稳定消息键
 * @param localeCode 规范化的语言标签
 * @param messageText 译文文本，可包含数字位置占位符
 */
public record I18nTranslation(
        String messageKey,
        String localeCode,
        String messageText) {
}
