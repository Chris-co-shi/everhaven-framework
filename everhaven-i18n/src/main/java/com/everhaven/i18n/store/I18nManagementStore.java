package com.everhaven.i18n.store;

import com.everhaven.i18n.model.I18nMessage;
import com.everhaven.i18n.model.I18nMessageAggregate;
import com.everhaven.i18n.model.Versioned;

import java.util.List;
import java.util.Optional;

/**
 * 当前 Owner 内的国际化管理持久化契约。
 *
 * <p>输入键、语言和文本必须已经规范化；不得返回 null 容器或元素。
 * 写入以完整聚合为原子单位，必须参与调用方工作单元，不得独立提交外层事务。
 * 所有聚合变更（包括仅修改译文）均须推进同一聚合版本。
 * 访问故障直接传播；明确的条件写入拒绝使用 {@link I18nStoreWriteException}。
 * 不提供删除、重命名、自动重试或版本重置能力。</p>
 */
public interface I18nManagementStore {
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

    /**
     * 原子创建完整聚合；已存在的 Key 不得被覆盖。
     * @return 与输入内容相同且具有非负初始版本的聚合
     * @throws I18nStoreWriteException Key 已存在时原因是 DUPLICATE_KEY
     */
    Versioned<I18nMessageAggregate> create(I18nMessageAggregate aggregate);

    /**
     * 按预期版本原子替换完整聚合状态（不要求物理删除和重建）。
     *
     * <p>仅当聚合存在且版本匹配时写入；输入为完整快照，未包含的译文不再属于新状态。
     * 版本比较、全部数据写入及版本推进必须原子完成；成功版本严格大于预期版本，
     * 即使内容未变化也须推进。失败不得留下部分写入或推进版本。
     * 成功返回表示当前工作单元内操作完成，不代表外层事务已提交。
     * 不得自动重试、重置或回绕版本。</p>
     *
     * @return 与输入内容相同且版本已推进的聚合
     * @throws I18nStoreWriteException 聚合不存在、版本冲突或版本耗尽时分别报告
     *         NOT_FOUND、VERSION_CONFLICT 或 VERSION_EXHAUSTED
     */
    Versioned<I18nMessageAggregate> replace(I18nMessageAggregate aggregate, long expectedVersion);
}
