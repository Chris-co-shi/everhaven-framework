package com.everhaven.i18n.management;

import com.everhaven.i18n.model.I18nMessage;
import com.everhaven.i18n.model.I18nMessageAggregate;
import com.everhaven.i18n.model.I18nTranslation;
import com.everhaven.i18n.model.Versioned;
import com.everhaven.i18n.runtime.I18nChangePublisher;
import com.everhaven.i18n.runtime.I18nChangedEvent;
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

    public I18nManagementService(I18nUnitOfWork work, I18nLocalePolicy locales, I18nChangePublisher changes) {
        this.work = new ValidatedI18nUnitOfWork(work);
        this.locales = Objects.requireNonNull(locales, "locales 不能为空");
        this.changes = Objects.requireNonNull(changes, "changes 不能为空");
    }

    /** 明确不提供启停状态时默认启用。 */
    public Versioned<I18nMessageAggregate> createMessage(String messageKey, String context) {
        return createMessage(messageKey, context, true);
    }

    public Versioned<I18nMessageAggregate> createMessage(String messageKey, String context, boolean enabled) {
        var aggregate = new I18nMessageAggregate(new I18nMessage(messageKey, context, enabled), List.of());
        return write(tx -> {
            var saved = tx.store().create(aggregate);
            if (enabled) notifyAfterCommit(tx, I18nChangedEvent.allLocales(aggregate.message().messageKey(), saved.version()));
            return saved;
        });
    }

    /** 修改上下文和启停状态，保留全部译文及稳定键。 */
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

    /** 获取所有消息的摘要及聚合版本，包含停用消息。 */
    public List<Versioned<I18nMessage>> messages() {
        return work.readManagement(I18nManagementQueryStore::findAllMessages);
    }

    /** 获取完整聚合及当前版本，作为编辑快照。 */
    public Versioned<I18nMessageAggregate> message(String messageKey) {
        String key = I18nRules.messageKey(messageKey);
        return work.readManagement(store -> requireAggregate(store, key));
    }

    /** 查询重复译文仅用于提醒，不影响保存。 */
    public List<String> duplicateMessageKeys(String messageKey, String localeCode, String messageText) {
        var translation = new I18nTranslation(messageKey, requireLocale(localeCode), messageText);
        return work.readManagement(store -> {
            requireAggregate(store, translation.messageKey());
            return store.findDuplicateMessageKeys(translation.messageKey(), translation.localeCode(), translation.messageText());
        });
    }

    /**
     * 创建或更新单个 Locale 的译文，保留其他语言。
     * 包括首次创建译文在内，必须提交读取时的聚合版本。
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
            String base = notify ? checkedLocale("baseLocale", locales.baseLocale()) : null;
            var saved = store.replace(aggregate, expectedVersion);
            if (notify) {
                var event = translation.localeCode().equals(base)
                        ? I18nChangedEvent.allLocales(translation.messageKey(), saved.version())
                        : I18nChangedEvent.locale(translation.messageKey(), saved.version(), translation.localeCode());
                notifyAfterCommit(tx, event);
            }
            return saved;
        });
    }

    private String requireLocale(String input) {
        String requested = I18nRules.localeCode(input);
        String actual = checkedLocale("requireLocale", locales.requireLocale(requested));
        if (!requested.equals(actual)) {
            throw new IllegalStateException("I18nLocalePolicy.requireLocale 不得替换编辑目标语言");
        }
        return actual;
    }

    private static String checkedLocale(String method, String value) {
        try {
            if (I18nRules.localeCode(value).equals(value)) return value;
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException("I18nLocalePolicy." + method + " 返回非法语言", exception);
        }
        throw new IllegalStateException("I18nLocalePolicy." + method + " 返回未规范化语言");
    }

    private void notifyAfterCommit(I18nWriteContext tx, I18nChangedEvent event) {
        tx.afterCommit(() -> changes.publish(event));
    }

    private static Versioned<I18nMessageAggregate> requireAggregate(I18nManagementQueryStore store, String key) {
        return store.findAggregate(key)
                .orElseThrow(() -> failure(I18nFailure.Kind.NOT_FOUND, "message_not_found"));
    }

    private static void requireVersion(Versioned<I18nMessageAggregate> current, long expectedVersion) {
        if (current.version() != expectedVersion) {
            throw failure(I18nFailure.Kind.CONFLICT, "stale_version");
        }
    }

    private <T> T write(Function<I18nWriteContext, T> action) {
        try {
            return work.writeManagement(action);
        } catch (I18nStoreWriteException exception) {
            // 在工作单元之外映射，避免吞掉异常使事务错误提交。
            throw switch (exception.reason()) {
                case DUPLICATE_KEY -> failure(I18nFailure.Kind.CONFLICT, "message_key_conflict");
                case NOT_FOUND -> failure(I18nFailure.Kind.NOT_FOUND, "message_not_found");
                case VERSION_CONFLICT -> failure(I18nFailure.Kind.CONFLICT, "stale_version");
                case VERSION_EXHAUSTED -> failure(I18nFailure.Kind.CONFLICT, "version_exhausted");
            };
        }
    }

    private static I18nFailure failure(I18nFailure.Kind kind, String suffix) {
        return new I18nFailure(kind, "framework.i18n." + suffix);
    }
}
