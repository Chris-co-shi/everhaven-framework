package com.everhaven.i18n.support;

import com.everhaven.i18n.store.I18nManagementQueryStore;
import com.everhaven.i18n.store.I18nReadStore;
import com.everhaven.i18n.transaction.I18nUnitOfWork;
import com.everhaven.i18n.transaction.I18nWriteContext;

import java.util.Objects;
import java.util.function.Function;

/**
 * 仅用于运行时读取的测试工作单元，不模拟真实事务或一致性快照。
 *
 * @param store 测试只读存储
 */
public record ReadOnlyTestUnitOfWork(I18nReadStore store) implements I18nUnitOfWork {
    /**
     * 构造测试工作单元。
     *
     * @param store 测试只读存储
     * @throws NullPointerException 存储为空引用
     */
    public ReadOnlyTestUnitOfWork {
        Objects.requireNonNull(store);
    }

    /**
     * 直接同步执行运行时回调。
     *
     * @param <T> 回调结果类型
     * @param action 运行时读取回调
     * @return 原回调结果
     */
    public <T> T readRuntime(Function<I18nReadStore, T> action) {
        return action.apply(store);
    }

    /**
     * 此测试替身不支持管理查询。
     *
     * @param <T> 回调结果类型
     * @param action 管理查询回调
     * @return 不返回正常结果
     * @throws UnsupportedOperationException 始终抛出
     */
    public <T> T readManagement(Function<I18nManagementQueryStore, T> action) {
        throw new UnsupportedOperationException();
    }

    /**
     * 此测试替身不支持管理写入。
     *
     * @param <T> 回调结果类型
     * @param action 管理写入回调
     * @return 不返回正常结果
     * @throws UnsupportedOperationException 始终抛出
     */
    public <T> T writeManagement(Function<I18nWriteContext, T> action) {
        throw new UnsupportedOperationException();
    }
}
