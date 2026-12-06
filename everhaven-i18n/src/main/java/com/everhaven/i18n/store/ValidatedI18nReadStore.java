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

    public ValidatedI18nReadStore(I18nReadStore delegate) {
        this.delegate = Objects.requireNonNull(delegate, "store 不能为空");
    }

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

    private record TranslationIdentity(String messageKey, String localeCode) {}
}
