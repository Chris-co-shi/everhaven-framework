package com.everhaven.i18n.support;

import com.everhaven.i18n.store.I18nManagementQueryStore;
import com.everhaven.i18n.store.I18nReadStore;
import com.everhaven.i18n.transaction.I18nUnitOfWork;
import com.everhaven.i18n.transaction.I18nWriteContext;

import java.util.Objects;
import java.util.function.Function;

/** Resolver Mock 测试专用，不提供真实事务或一致性保证。 */
public record ReadOnlyTestUnitOfWork(I18nReadStore store) implements I18nUnitOfWork {
    public ReadOnlyTestUnitOfWork {
        Objects.requireNonNull(store);
    }

    public <T> T readRuntime(Function<I18nReadStore, T> action) {
        return action.apply(store);
    }

    public <T> T readManagement(Function<I18nManagementQueryStore, T> action) {
        throw new UnsupportedOperationException();
    }

    public <T> T writeManagement(Function<I18nWriteContext, T> action) {
        throw new UnsupportedOperationException();
    }
}
