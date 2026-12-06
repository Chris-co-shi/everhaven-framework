package com.everhaven.i18n.support;

import com.everhaven.i18n.model.I18nMessage;
import com.everhaven.i18n.model.I18nTranslation;
import com.everhaven.i18n.store.I18nReadStore;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * 用于消息存在性测试的确定性 Stub，不依赖 Mockito 的返回值处理。
 * 不允许访问无关消息、启用消息列表或译文。
 */
public final class SingleMessageReadStore implements I18nReadStore {
    private final String expectedKey;
    private final Optional<I18nMessage> result;
    private int lookupCount;

    public SingleMessageReadStore(String expectedKey, Optional<I18nMessage> result) {
        this.expectedKey = Objects.requireNonNull(expectedKey);
        this.result = Objects.requireNonNull(result);
    }

    @Override
    public Optional<I18nMessage> findMessage(String messageKey) {
        if (!expectedKey.equals(messageKey)) {
            throw new AssertionError("Unexpected message key: " + messageKey);
        }
        lookupCount++;
        return result;
    }

    @Override
    public List<I18nMessage> findEnabledMessages() {
        throw new AssertionError("Unexpected enabled messages query");
    }

    @Override
    public List<I18nTranslation> findTranslations(
            Collection<String> messageKeys, Collection<String> localeCodes) {
        throw new AssertionError("Unexpected translation query");
    }

    public int lookupCount() {
        return lookupCount;
    }
}
