package com.everhaven.i18n.store;

import com.everhaven.i18n.model.I18nMessage;
import com.everhaven.i18n.model.I18nTranslation;
import com.everhaven.i18n.validation.I18nRules;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.UnaryOperator;

/**
 * 验证可在运行时观察的读取契约，并防御可变返回集合。
 * 不捕获底层异常，不验证实际 Owner 隔离、查询次数或事务隔离。
 */
public final class ValidatedI18nReadStore implements I18nReadStore {
    private final I18nReadStore delegate;

    /**
     * 包装运行时存储并校验可观察的读取契约。
     *
     * @param delegate 宿主只读存储
     * @throws NullPointerException 存储为空引用
     */
    public ValidatedI18nReadStore(I18nReadStore delegate) {
        this.delegate = Objects.requireNonNull(delegate, "store 不能为空");
    }

    /**
     * {@inheritDoc}
     *
     * @throws I18nStoreContractException 返回容器为空引用或消息键不匹配
     */
    @Override
    public Optional<I18nMessage> findMessage(String messageKey) {
        requireCanonical(messageKey, I18nRules::messageKey);
        var result = delegate.findMessage(messageKey);
        if (result == null) {
            throw violation("findMessage", "返回 null Optional");
        }
        if (result.isPresent() && !messageKey.equals(result.get().messageKey())) {
            throw violation("findMessage", "返回消息键与请求不匹配");
        }
        return result;
    }

    /**
     * {@inheritDoc}
     *
     * @throws I18nStoreContractException 返回停用消息、重复键或空引用
     */
    @Override
    public List<I18nMessage> findEnabledMessages() {
        var result = snapshot("findEnabledMessages", delegate.findEnabledMessages());
        Set<String> seen = new HashSet<>();
        for (var message : result) {
            if (!message.enabled()) {
                throw violation("findEnabledMessages", "包含停用消息");
            }
            if (!seen.add(message.messageKey())) {
                throw violation("findEnabledMessages", "包含重复消息键");
            }
        }
        return List.copyOf(result);
    }

    /**
     * {@inheritDoc}
     *
     * @throws I18nStoreContractException 返回译文越界、重复或为空引用
     */
    @Override
    public List<I18nTranslation> findTranslations(
            Collection<String> messageKeys, Collection<String> localeCodes) {
        var keys = canonicalValues(messageKeys, I18nRules::messageKey);
        var locales = canonicalValues(localeCodes, I18nRules::localeCode);
        if (keys.isEmpty() || locales.isEmpty()) {
            return List.of();
        }
        var result = snapshot("findTranslations",
                delegate.findTranslations(List.copyOf(keys), List.copyOf(locales)));
        Set<TranslationIdentity> seen = new HashSet<>();
        for (var translation : result) {
            if (!keys.contains(translation.messageKey()) || !locales.contains(translation.localeCode())) {
                throw violation("findTranslations", "返回译文超出请求范围");
            }
            if (!seen.add(new TranslationIdentity(translation.messageKey(), translation.localeCode()))) {
                throw violation("findTranslations", "包含重复消息键与语言组合");
            }
        }
        return List.copyOf(result);
    }

    private static <T> List<T> snapshot(String method, List<T> values) {
        if (values == null) {
            throw violation(method, "返回 null List");
        }
        List<T> snapshot = new ArrayList<>(values);
        if (snapshot.stream().anyMatch(Objects::isNull)) {
            throw violation(method, "返回集合包含 null 元素");
        }
        return snapshot;
    }

    /**
     * 校验并按输入顺序去重查询参数。
     *
     * @param values 查询集合
     * @param normalize 规范化函数
     * @return 去重后的查询值
     * @throws NullPointerException 集合为空引用
     * @throws IllegalArgumentException 值不合法或未规范化
     */
    private static Set<String> canonicalValues(Collection<String> values, UnaryOperator<String> normalize) {
        Objects.requireNonNull(values, "查询集合不能为空");
        Set<String> result = new LinkedHashSet<>();
        for (String value : values) {
            requireCanonical(value, normalize);
            result.add(value);
        }
        return result;
    }

    private static void requireCanonical(String value, UnaryOperator<String> normalize) {
        if (!normalize.apply(value).equals(value)) {
            throw new IllegalArgumentException("Store 查询参数必须已规范化");
        }
    }

    private static I18nStoreContractException violation(String method, String reason) {
        return new I18nStoreContractException(method + ": " + reason);
    }

    /**
     * 用于检测重复译文的组合身份。
     *
     * @param messageKey 消息键
     * @param localeCode 语言标签
     */
    private record TranslationIdentity(String messageKey, String localeCode) {}
}
