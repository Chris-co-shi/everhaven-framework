package com.everhaven.i18n.store;

import com.everhaven.i18n.model.I18nMessage;
import com.everhaven.i18n.model.I18nTranslation;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * 当前 Owner 内的运行时只读 SPI。
 *
 * <p>输入键与语言均为规范化值；不得返回 null 容器或元素，不得产生写副作用。
 * 存储故障必须传播，不得伪装为缺失。接口不承诺跨调用的一致性快照；
 * Owner 隔离和实际批量访问由宿主实现与集成测试保证。</p>
 */
public interface I18nReadStore {
    /**
     * 读取指定键的启用或停用消息。
     * @return 键精确匹配的消息，或 {@link Optional#empty()}
     */
    Optional<I18nMessage> findMessage(String messageKey);

    /**
     * 批量读取全部启用消息。
     * @return 按任意顺序返回唯一消息键的启用消息；不存在时为空列表
     */
    List<I18nMessage> findEnabledMessages();

    /**
     * 批量读取指定消息与候选语言范围内的译文。
     *
     * <p>任一集合为空时返回空列表；不得逐键访问。
     * 每个消息键与语言组合至多一条译文，不保证顺序。
     * 缺失的组合允许不返回。</p>
     */
    List<I18nTranslation> findTranslations(
            Collection<String> messageKeys,
            Collection<String> localeCodes
    );
}
