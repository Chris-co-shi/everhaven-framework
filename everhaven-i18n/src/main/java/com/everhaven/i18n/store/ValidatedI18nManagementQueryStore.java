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
 * 验证管理查询 SPI 的可观察契约。
 */
public final class ValidatedI18nManagementQueryStore implements I18nManagementQueryStore {
    private final I18nManagementQueryStore delegate;

    /**
     * 包装管理查询存储。
     *
     * @param delegate 宿主查询存储
     * @throws NullPointerException 存储为空引用
     */
    public ValidatedI18nManagementQueryStore(I18nManagementQueryStore delegate) {
        this.delegate = Objects.requireNonNull(delegate, "store 不能为空");
    }

    /**
     * {@inheritDoc}
     *
     * @throws I18nStoreContractException 返回容器为空引用或聚合身份不匹配
     */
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

    /**
     * {@inheritDoc}
     *
     * @throws I18nStoreContractException 返回空引用、空元素或重复键
     */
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

    /**
     * {@inheritDoc}
     *
     * @throws I18nStoreContractException 返回非法、重复或当前消息键
     */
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
