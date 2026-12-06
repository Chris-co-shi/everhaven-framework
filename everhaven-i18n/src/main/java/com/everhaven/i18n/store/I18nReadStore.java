package com.everhaven.i18n.store;
import com.everhaven.i18n.model.I18nMessage;
import com.everhaven.i18n.model.I18nTranslation;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * 国际化运行时数据读取契约。
 *
 * <p>所有读取限定在当前 Owner 范围内，
 * 不暴露持久化主键、编辑版本及审计信息。
 * 数据访问失败必须抛出异常，不得伪装为数据不存在。</p>
 */
public interface I18nReadStore {

    /**
     * 根据稳定消息键查询消息定义，包含启用和停用状态。
     *
     * @return 消息不存在时返回 Optional.empty()
     */
    Optional<I18nMessage> findMessage(String messageKey);

    /**
     * 批量读取当前 Owner 下所有启用的消息。
     *
     * @return 启用消息集合，不存在时返回空集合
     */
    List<I18nMessage> findEnabledMessages();

    /**
     * 批量读取指定消息与语言范围内的译文。
     *
     * <p>同一消息键与语言组合至多返回一条译文。
     * 任一输入集合为空时返回空集合。
     * 不允许退化为逐消息查询，不保证返回顺序。</p>
     */
    List<I18nTranslation> findTranslations(
            Collection<String> messageKeys,
            Collection<String> localeCodes
    );
}