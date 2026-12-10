package com.everhaven.i18n.store;

import com.everhaven.i18n.model.I18nMessageAggregate;
import com.everhaven.i18n.model.Versioned;

/**
 * 当前 Owner 内的国际化管理持久化契约。
 *
 * <p>输入键、语言和文本必须已经规范化；不得返回 null 容器或元素。
 * 写入以完整聚合为原子单位，必须参与调用方工作单元，不得独立提交外层事务。
 * 所有聚合变更（包括仅修改译文）均须推进同一聚合版本。
 * 访问故障直接传播；明确的条件写入拒绝使用 {@link I18nStoreWriteException}。
 * 不提供删除、重命名、自动重试或版本重置能力。</p>
 */
public interface I18nManagementStore extends I18nManagementQueryStore {
    /**
     * 原子创建完整聚合，不覆盖已有消息键。
     *
     * @param aggregate 待创建的聚合
     * @return 与输入内容相同且具有非负初始版本的聚合
     * @throws I18nStoreWriteException 消息键已存在，原因为 DUPLICATE_KEY
     */
    Versioned<I18nMessageAggregate> create(I18nMessageAggregate aggregate);

    /**
     * 按预期版本原子替换完整聚合状态。
     * <p>未包含的译文不再属于新状态，但不要求物理删除重建。比较版本、写入全部状态及推进版本必须原子完成。
     * 成功版本严格大于预期版本，即使内容未变化也须推进；失败不留下部分写入。
     * 不自动重试、重置或回绕版本。返回表示工作单元内操作完成，不代表外层事务已提交。</p>
     *
     * @param aggregate 完整的新聚合快照
     * @param expectedVersion 调用方读取时的聚合版本
     * @return 与输入内容相同且版本已推进的聚合
     * @throws I18nStoreWriteException 不存在、版本冲突或耗尽，分别报告 NOT_FOUND、VERSION_CONFLICT 或 VERSION_EXHAUSTED
     */
    Versioned<I18nMessageAggregate> replace(I18nMessageAggregate aggregate, long expectedVersion);
}
