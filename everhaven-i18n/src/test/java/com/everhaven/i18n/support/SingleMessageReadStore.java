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

    /**
     * 构造只接受指定消息键的确定性测试替身。
     *
     * @param expectedKey 期望查询的键
     * @param result 预设的查询结果
     * @throws NullPointerException 任一参数为空引用
     */
    public SingleMessageReadStore(String expectedKey, Optional<I18nMessage> result) {
        this.expectedKey = Objects.requireNonNull(expectedKey);
        this.result = Objects.requireNonNull(result);
    }

    /**
     * {@inheritDoc}
     *
     * @throws AssertionError 查询键不是预设键
     */
    @Override
    public Optional<I18nMessage> findMessage(String messageKey) {
        if (!expectedKey.equals(messageKey)) {
            throw new AssertionError("Unexpected message key: " + messageKey);
        }
        lookupCount++;
        return result;
    }

    /**
     * 此测试替身不允许批量消息查询。
     *
     * @return 不返回正常结果
     * @throws AssertionError 始终抛出
     */
    @Override
    public List<I18nMessage> findEnabledMessages() {
        throw new AssertionError("Unexpected enabled messages query");
    }

    /**
     * 此测试替身不允许译文查询。
     *
     * @param messageKeys 消息键集合
     * @param localeCodes 语言集合
     * @return 不返回正常结果
     * @throws AssertionError 始终抛出
     */
    @Override
    public List<I18nTranslation> findTranslations(
            Collection<String> messageKeys, Collection<String> localeCodes) {
        throw new AssertionError("Unexpected translation query");
    }

    /**
     * 获取成功匹配预期键的查询次数。
     *
     * @return 查询次数
     */
    public int lookupCount() {
        return lookupCount;
    }
}
