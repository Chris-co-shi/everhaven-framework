package com.everhaven.i18n.store;

import com.everhaven.i18n.model.I18nMessage;
import com.everhaven.i18n.model.I18nMessageAggregate;
import com.everhaven.i18n.model.Versioned;
import com.everhaven.i18n.validation.I18nRules;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * 验证管理 SPI 的可观察契约；写操作及返回值校验必须位于同一可回滚工作单元。
 */
public final class ValidatedI18nManagementStore implements I18nManagementStore {
    private final I18nManagementStore delegate;
    private final I18nManagementQueryStore queries;

    /**
     * 包装宿主管理存储，复用查询契约防御层。
     *
     * @param delegate 宿主管理存储
     * @throws NullPointerException 存储为空引用
     */
    public ValidatedI18nManagementStore(I18nManagementStore delegate) {
        this.delegate = Objects.requireNonNull(delegate, "store 不能为空");
        this.queries = new ValidatedI18nManagementQueryStore(delegate);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<Versioned<I18nMessageAggregate>> findAggregate(String messageKey) {
        return queries.findAggregate(messageKey);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<Versioned<I18nMessage>> findAllMessages() {
        return queries.findAllMessages();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<String> findDuplicateMessageKeys(String messageKey, String localeCode, String messageText) {
        return queries.findDuplicateMessageKeys(messageKey, localeCode, messageText);
    }

    /**
     * {@inheritDoc}
     *
     * @throws I18nStoreContractException 返回聚合为空或与请求不一致
     */
    @Override
    public Versioned<I18nMessageAggregate> create(I18nMessageAggregate aggregate) {
        Objects.requireNonNull(aggregate, "aggregate 不能为空");
        return validateSaved("create", aggregate, delegate.create(aggregate));
    }

    /**
     * {@inheritDoc}
     *
     * @throws I18nStoreContractException 返回内容不一致或版本未严格推进
     */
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

    /**
     * 检查存储返回的完整聚合是否符合请求。
     *
     * @param method 存储操作名称
     * @param expected 期望的聚合内容
     * @param result 存储返回的版本化聚合
     * @return 验证后的结果
     * @throws I18nStoreContractException 结果为空或内容不一致
     */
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

    private static I18nStoreContractException violation(String method, String reason) {
        return new I18nStoreContractException(method + ": " + reason);
    }
}
