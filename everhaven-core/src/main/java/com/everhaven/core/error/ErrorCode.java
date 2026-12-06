package com.everhaven.core.error;

/**
 * 平台稳定错误码契约。
 *
 * <p>该契约只描述机器可识别错误码与消息解析元数据，不依赖 HTTP、Spring Web、国际化实现或 JSON 序列化。
 * 各模块自行定义具体 ErrorCode，并在各自协议适配层决定 HTTP 状态与国际化解析方式。</p>
 */
public interface ErrorCode {

    /**
     * 获取稳定机器错误码。
     *
     * @return 稳定机器错误码
     */
    String code();

    /**
     * 获取国际化资源键。
     *
     * @return 国际化消息键
     */
    String messageKey();

    /**
     * 获取缺少译文时的默认展示文本。
     *
     * @return 默认展示消息
     */
    String defaultMessage();
}
