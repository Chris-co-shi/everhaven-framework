package com.everhaven.i18n.model;

/**
 * 国际化消息定义，不包含宿主的持久化主键或审计字段。
 *
 * <p>消息以当前 Owner 内唯一且不可变的 {@code messageKey} 标识。
 * 上下文用于辅助理解和翻译；启停状态决定消息是否参与运行时解析。</p>
 *
 * @param <ID> 当前未使用的泛型参数，待持久化 SPI 重构时收敛
 * @param messageKey 当前 Owner 内唯一且不可变的消息键
 * @param context 翻译上下文，用于说明消息的业务含义和使用场景
 * @param enabled 是否参与运行时消息解析和 Bundle 构建
 * @param version 当前消息的编辑版本，用于检测并发修改；并发控制由 Store 实现
 */
public record I18nMessage<ID>(String messageKey, String context,
                          boolean enabled, long version) {
}
