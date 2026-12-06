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
     *
     * @param messageKey 规范化消息键
     * @return 精确匹配的消息；合法缺失时为空
     * @throws IllegalArgumentException 查询参数非法
     */
    Optional<I18nMessage> findMessage(String messageKey);

    /**
     * 批量读取当前 Owner 的全部启用消息。
     *
     * @return 无重复消息键的启用消息列表，缺失时为空列表
     */
    List<I18nMessage> findEnabledMessages();

    /**
     * 批量读取指定消息和候选语言的译文。
     * <p>任一集合为空时返回空列表，不得逐键访问；每个键和语言组合至多返回一条。
     * 缺失组合允许不返回，不保证返回顺序。</p>
     *
     * @param messageKeys 规范化消息键集合
     * @param localeCodes 规范化语言标签集合
     * @return 指定范围内的译文列表
     */
    List<I18nTranslation> findTranslations(
            Collection<String> messageKeys,
            Collection<String> localeCodes
    );
}
