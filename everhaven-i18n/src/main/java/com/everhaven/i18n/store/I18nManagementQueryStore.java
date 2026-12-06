package com.everhaven.i18n.store;

import com.everhaven.i18n.model.I18nMessage;
import com.everhaven.i18n.model.I18nMessageAggregate;
import com.everhaven.i18n.model.Versioned;

import java.util.List;
import java.util.Optional;

/**
 * 当前 Owner 的只读管理查询 SPI。输入须规范化；容器和元素不得为 null。
 * 不产生写副作用，访问失败直接传播。
 */
public interface I18nManagementQueryStore {
    /**
     * 从同一一致性视图读取完整聚合及对应版本。
     *
     * @param messageKey 规范化消息键
     * @return 精确匹配的版本化聚合；合法缺失时为空
     */
    Optional<Versioned<I18nMessageAggregate>> findAggregate(String messageKey);

    /**
     * 查询当前 Owner 的启用和停用消息摘要及版本。
     *
     * @return 无重复消息键的版本化摘要列表，无结果时为空，不要求顺序
     */
    List<Versioned<I18nMessage>> findAllMessages();

    /**
     * 查找同语言、文本完全相同的其他消息键。
     * <p>包含启用及停用项，仅作为提示，不锁定文本或保证后续保存时仍重复。</p>
     *
     * @param messageKey 当前编辑消息键
     * @param localeCode 规范化语言
     * @param messageText 待比较的原始译文
     * @return 无重复且不包含当前键的消息键列表
     */
    List<String> findDuplicateMessageKeys(String messageKey, String localeCode, String messageText);
}
