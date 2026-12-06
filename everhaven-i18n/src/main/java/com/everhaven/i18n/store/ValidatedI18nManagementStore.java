package com.everhaven.i18n.store;

import com.everhaven.i18n.model.I18nMessage;
import com.everhaven.i18n.model.I18nMessageAggregate;
import com.everhaven.i18n.model.Versioned;
import com.everhaven.i18n.validation.I18nRules;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.UnaryOperator;

/**
 * 验证管理 SPI 的可观察契约；不执行实际持久化、CAS、事务或重试。
 * 写操作及其返回值校验必须位于同一个可回滚工作单元内。
 */
public final class ValidatedI18nManagementStore implements I18nManagementStore {
    private final I18nManagementStore delegate;

    public ValidatedI18nManagementStore(I18nManagementStore delegate) {
        this.delegate = Objects.requireNonNull(delegate, "store 不能为空");
    }

    @Override
    public Optional<Versioned<I18nMessageAggregate>> findAggregate(String messageKey) {
        requireCanonical(messageKey, I18nRules::messageKey);
        var result = delegate.findAggregate(messageKey);
        if (result == null) {
            throw violation("findAggregate", "返回 null Optional");
        }
        if (result.isPresent() && !messageKey.equals(result.get().value().message().messageKey())) {
            throw violation("findAggregate", "返回消息键与请求不匹配");
        }
        return result;
    }

    @Override
    public List<Versioned<I18nMessage>> findAllMessages() {
        var result = snapshot("findAllMessages", delegate.findAllMessages());
        Set<String> seen = new HashSet<>();
        for (var message : result) {
            if (!seen.add(message.value().messageKey())) {
                throw violation("findAllMessages", "包含重复消息键");
            }
        }
        return List.copyOf(result);
    }

    @Override
    public List<String> findDuplicateMessageKeys(String messageKey, String localeCode, String messageText) {
        requireCanonical(messageKey, I18nRules::messageKey);
        requireCanonical(localeCode, I18nRules::localeCode);
        requireCanonical(messageText, I18nRules::translationText);
        I18nRules.placeholders(messageText);
        var result = snapshot("findDuplicateMessageKeys",
                delegate.findDuplicateMessageKeys(messageKey, localeCode, messageText));
        Set<String> seen = new HashSet<>();
        for (String key : result) {
            try {
                requireCanonical(key, I18nRules::messageKey);
            } catch (IllegalArgumentException exception) {
                throw violation("findDuplicateMessageKeys", "包含非法或未规范化消息键");
            }
            if (messageKey.equals(key)) {
                throw violation("findDuplicateMessageKeys", "包含当前消息键");
            }
            if (!seen.add(key)) {
                throw violation("findDuplicateMessageKeys", "包含重复消息键");
            }
        }
        return List.copyOf(result);
    }

    @Override
    public Versioned<I18nMessageAggregate> create(I18nMessageAggregate aggregate) {
        Objects.requireNonNull(aggregate, "aggregate 不能为空");
        return validateSaved("create", aggregate, delegate.create(aggregate));
    }

    @Override
    public Versioned<I18nMessageAggregate> replace(I18nMessageAggregate aggregate, long expectedVersion) {
        Objects.requireNonNull(aggregate, "aggregate 不能为空");
        I18nRules.version(expectedVersion);
        var result = validateSaved("replace", aggregate, delegate.replace(aggregate, expectedVersion));
        if (result.version() <= expectedVersion) {
            throw violation("replace", "成功写入后版本未推进");
        }
        return result;
    }

    private static Versioned<I18nMessageAggregate> validateSaved(
            String method, I18nMessageAggregate expected, Versioned<I18nMessageAggregate> result) {
        if (result == null) {
            throw violation(method, "返回 null Versioned");
        }
        if (!expected.equals(result.value())) {
            throw violation(method, "返回聚合状态与请求不一致");
        }
        return result;
    }

    private static <T> List<T> snapshot(String method, List<T> values) {
        if (values == null) {
            throw violation(method, "返回 null List");
        }
        List<T> result = new ArrayList<>(values);
        if (result.stream().anyMatch(Objects::isNull)) {
            throw violation(method, "返回集合包含 null 元素");
        }
        return result;
    }

    private static void requireCanonical(String value, UnaryOperator<String> normalize) {
        if (!normalize.apply(value).equals(value)) {
            throw new IllegalArgumentException("Store 参数必须已规范化");
        }
    }

    private static I18nStoreContractException violation(String method, String reason) {
        return new I18nStoreContractException(method + ": " + reason);
    }
}
