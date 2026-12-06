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
     * 读取完整聚合与其对应版本，二者必须来自同一一致性视图。
     * @return 当前 Owner 内精确匹配的聚合；不存在时为空
     */
    Optional<Versioned<I18nMessageAggregate>> findAggregate(String messageKey);

    /**
     * 查询启用及停用的消息定义，每个 Key 唯一。
     * @return 消息与各自聚合版本的列表；无结果时为空，不要求顺序
     */
    List<Versioned<I18nMessage>> findAllMessages();

    /**
     * 查询同语言、精确文本相同且属于其他消息的稳定 Key，仅作为用户提醒。
     * 包含启用及停用项，不锁定文本或保证后续保存时仍然重复。
     * @return 无重复且不包含当前 Key 的规范化键列表，无结果时为空
     */
    List<String> findDuplicateMessageKeys(String messageKey, String localeCode, String messageText);
}
