package com.everhaven.i18n.management;

import com.everhaven.i18n.model.I18nMessage;
import com.everhaven.i18n.model.I18nMessageAggregate;
import com.everhaven.i18n.model.I18nTranslation;
import com.everhaven.i18n.model.Versioned;
import com.everhaven.i18n.runtime.I18nChangePublisher;
import com.everhaven.i18n.runtime.I18nChangedEvent;
import com.everhaven.i18n.runtime.I18nFallbackPolicy;
import com.everhaven.i18n.runtime.I18nLocalePolicy;
import com.everhaven.i18n.store.I18nManagementQueryStore;
import com.everhaven.i18n.store.I18nStoreWriteException;
import com.everhaven.i18n.transaction.I18nUnitOfWork;
import com.everhaven.i18n.transaction.I18nWriteContext;
import com.everhaven.i18n.transaction.ValidatedI18nUnitOfWork;
import com.everhaven.i18n.validation.I18nRules;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

/**
 * 当前 Owner 的消息管理用例。所有写入与返回校验均在工作单元内部；
 * 变更通知仅注册到实际提交后执行。返回版本为整个消息聚合的版本。
 */
public final class I18nManagementService {
    private final I18nUnitOfWork work;
    private final I18nLocalePolicy locales;
    private final I18nChangePublisher changes;

    /**
     * 创建管理服务并自动包装宿主工作单元的契约防御层。
     *
     * @param work 宿主事务工作单元
     * @param locales 管理端语言许可及基础语言策略
     * @param changes 提交后事件交付器
     * @throws NullPointerException 任一依赖为空引用
     */
    public I18nManagementService(I18nUnitOfWork work, I18nLocalePolicy locales, I18nChangePublisher changes) {
        this.work = new ValidatedI18nUnitOfWork(work);
        this.locales = Objects.requireNonNull(locales, "locales 不能为空");
        this.changes = Objects.requireNonNull(changes, "changes 不能为空");
    }

    /**
     * 创建默认启用且暂无译文的消息。
     *
     * @param messageKey 稳定消息键
     * @param context 可空翻译上下文
     * @return 新建聚合及版本
     * @throws I18nFailure 消息键已存在
     * @throws IllegalArgumentException 输入非法
     */
    public Versioned<I18nMessageAggregate> createMessage(String messageKey, String context) {
        return createMessage(messageKey, context, true);
    }

    /**
     * 按指定启停状态创建空译文聚合；启用时注册全语言失效通知。
     *
     * @param messageKey 稳定消息键
     * @param context 可空翻译上下文
     * @param enabled 是否启用
     * @return 新建聚合及版本
     * @throws I18nFailure 消息键已存在
     * @throws IllegalArgumentException 输入非法
     */
    public Versioned<I18nMessageAggregate> createMessage(String messageKey, String context, boolean enabled) {
        var aggregate = new I18nMessageAggregate(new I18nMessage(messageKey, context, enabled), List.of());
        return write(tx -> {
            var saved = tx.store().create(aggregate);
            if (enabled) notifyAfterCommit(tx, I18nChangedEvent.allLocales(aggregate.message().messageKey(), saved.version()));
            return saved;
        });
    }

    /**
     * 按预期聚合版本修改翻译上下文和启停状态，保留译文及稳定键。
     * <p>仅启停变化注册全语言失效通知。</p>
     *
     * @param messageKey 稳定消息键
     * @param context 可空翻译上下文
     * @param enabled 新启停状态
     * @param expectedVersion 调用方读取时的聚合版本
     * @return 更新后的完整聚合及版本
     * @throws I18nFailure 聚合缺失、版本冲突或耗尽
     * @throws IllegalArgumentException 输入非法
     */
    public Versioned<I18nMessageAggregate> updateMessage(
            String messageKey, String context, boolean enabled, long expectedVersion) {
        var message = new I18nMessage(messageKey, context, enabled);
        I18nRules.version(expectedVersion);
        return write(tx -> {
            var store = tx.store();
            var current = requireAggregate(store, message.messageKey());
            requireVersion(current, expectedVersion);
            var saved = store.replace(new I18nMessageAggregate(message, current.value().translations()), expectedVersion);
            if (current.value().message().enabled() != enabled) {
                notifyAfterCommit(tx, I18nChangedEvent.allLocales(message.messageKey(), saved.version()));
            }
            return saved;
        });
    }

    /**
     * 获取当前 Owner 的全部消息摘要，包含停用消息。
     *
     * @return 消息定义及对应聚合版本的不可变列表
     */
    public List<Versioned<I18nMessage>> messages() {
        return work.readManagement(I18nManagementQueryStore::findAllMessages);
    }

    /**
     * 获取完整聚合及当前版本，用作管理端编辑快照。
     *
     * @param messageKey 稳定消息键
     * @return 完整聚合及版本
     * @throws I18nFailure 消息不存在
     * @throws IllegalArgumentException 消息键非法
     */
    public Versioned<I18nMessageAggregate> message(String messageKey) {
        String key = I18nRules.messageKey(messageKey);
        return work.readManagement(store -> requireAggregate(store, key));
    }

    /**
     * 查询相同语言、相同原始译文的其他消息键，仅作提示。
     *
     * @param messageKey 当前编辑消息键
     * @param localeCode 目标语言标签
     * @param messageText 待比较原始文本
     * @return 不含当前键的重复译文消息键列表
     * @throws I18nFailure 当前消息不存在
     * @throws IllegalArgumentException 输入非法或目标语言不受支持
     */
    public List<String> duplicateMessageKeys(String messageKey, String localeCode, String messageText) {
        var translation = new I18nTranslation(messageKey, requireLocale(localeCode), messageText);
        return work.readManagement(store -> {
            requireAggregate(store, translation.messageKey());
            return store.findDuplicateMessageKeys(translation.messageKey(), translation.localeCode(), translation.messageText());
        });
    }

    /**
     * 创建或修改单语言译文并保留其他语言。
     * <p>所有编辑均需预期聚合版本；跨语言占位符集合必须一致。
     * 可见译文变化时在同一工作单元注册提交后通知，无变化仍推进版本。</p>
     *
     * @param messageKey 稳定消息键
     * @param localeCode 目标语言标签
     * @param messageText 原始译文模板
     * @param expectedVersion 调用方读取时的聚合版本
     * @return 保存后的完整聚合及版本
     * @throws I18nFailure 消息缺失、版本冲突或耗尽、跨语言占位符不一致
     * @throws IllegalArgumentException 输入非法或目标语言不受支持
     * @throws IllegalStateException 语言策略返回非法结果
     */
    public Versioned<I18nMessageAggregate> saveTranslation(
            String messageKey, String localeCode, String messageText, long expectedVersion) {
        var translation = new I18nTranslation(messageKey, requireLocale(localeCode), messageText);
        I18nRules.version(expectedVersion);
        return write(tx -> {
            var store = tx.store();
            var current = requireAggregate(store, translation.messageKey());
            requireVersion(current, expectedVersion);
            var previous = current.value();
            var positions = I18nRules.placeholders(translation.messageText());
            var next = new ArrayList<I18nTranslation>();
            boolean changed = true;
            for (var existing : previous.translations()) {
                if (existing.localeCode().equals(translation.localeCode())) {
                    changed = !existing.equals(translation);
                } else {
                    if (!I18nRules.placeholders(existing.messageText()).equals(positions)) {
                        throw failure(I18nFailure.Kind.CONFLICT, "placeholder_mismatch");
                    }
                    next.add(existing);
                }
            }
            next.add(translation);
            var aggregate = new I18nMessageAggregate(previous.message(), next);
            // 仅在可见内容变化时计算失效范围；无变化仍执行 CAS 并推进版本。
            boolean notify = previous.message().enabled() && changed;
            String base = notify ? I18nFallbackPolicy.checkedLocale("baseLocale", locales.baseLocale()) : null;
            var saved = store.replace(aggregate, expectedVersion);
            if (notify) {
                var event = I18nFallbackPolicy.affectsAllLocales(translation.localeCode(), base)
                        ? I18nChangedEvent.allLocales(translation.messageKey(), saved.version())
                        : I18nChangedEvent.locale(translation.messageKey(), saved.version(), translation.localeCode());
                notifyAfterCommit(tx, event);
            }
            return saved;
        });
    }

    /**
     * 校验目标语言且禁止宿主策略替换编辑目标。
     *
     * @param input 原始语言标签
     * @return 规范化且允许保存的语言
     * @throws IllegalStateException 策略返回非法语言或替换目标
     */
    private String requireLocale(String input) {
        String requested = I18nRules.localeCode(input);
        String actual = I18nFallbackPolicy.checkedLocale("requireLocale", locales.requireLocale(requested));
        if (!requested.equals(actual)) {
            throw new IllegalStateException("I18nLocalePolicy.requireLocale 不得替换编辑目标语言");
        }
        return actual;
    }

    /**
     * 将事件交付注册到实际提交后的回调。
     *
     * @param tx 当前写工作单元
     * @param event 变更事件
     */
    private void notifyAfterCommit(I18nWriteContext tx, I18nChangedEvent event) {
        tx.afterCommit(() -> changes.publish(event));
    }

    /**
     * 读取必需的完整聚合。
     *
     * @param store 当前管理查询存储
     * @param key 规范化消息键
     * @return 当前聚合及版本
     * @throws I18nFailure 聚合不存在
     */
    private static Versioned<I18nMessageAggregate> requireAggregate(I18nManagementQueryStore store, String key) {
        return store.findAggregate(key)
                .orElseThrow(() -> failure(I18nFailure.Kind.NOT_FOUND, "message_not_found"));
    }

    /**
     * 检查编辑快照版本是否仍然匹配。
     *
     * @param current 当前聚合
     * @param expectedVersion 预期版本
     * @throws I18nFailure 版本不匹配
     */
    private static void requireVersion(Versioned<I18nMessageAggregate> current, long expectedVersion) {
        if (current.version() != expectedVersion) {
            throw failure(I18nFailure.Kind.CONFLICT, "stale_version");
        }
    }

    /**
     * 执行写工作单元，在其外部映射明确的条件写入拒绝。
     * <p>不得在回调内部吞掉存储异常，否则可能错误提交。</p>
     *
     * @param <T> 用例结果类型
     * @param action 写回调
     * @return 工作单元返回的用例结果
     * @throws I18nFailure 明确的存储条件写入拒绝
     */
    private <T> T write(Function<I18nWriteContext, T> action) {
        try {
            return work.writeManagement(action);
        } catch (I18nStoreWriteException exception) {
            // 在工作单元之外映射，避免吞掉异常使事务错误提交。
            throw switch (exception.reason()) {
                case DUPLICATE_KEY -> failure(I18nFailure.Kind.CONFLICT, "message_key_conflict", exception);
                case NOT_FOUND -> failure(I18nFailure.Kind.NOT_FOUND, "message_not_found", exception);
                case VERSION_CONFLICT -> failure(I18nFailure.Kind.CONFLICT, "stale_version", exception);
                case VERSION_EXHAUSTED -> failure(I18nFailure.Kind.CONFLICT, "version_exhausted", exception);
            };
        }
    }

    private static I18nFailure failure(I18nFailure.Kind kind, String suffix) {
        return new I18nFailure(kind, "framework.i18n." + suffix);
    }

    private static I18nFailure failure(I18nFailure.Kind kind, String suffix, Throwable cause) {
        return new I18nFailure(kind, "framework.i18n." + suffix, cause);
    }
}
