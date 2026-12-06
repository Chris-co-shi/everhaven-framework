package com.everhaven.i18n.transaction;

import com.everhaven.i18n.model.I18nMessage;
import com.everhaven.i18n.store.*;
import com.everhaven.i18n.support.InMemoryI18nUnitOfWork;
import org.junit.jupiter.api.Test;

import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 验证防御层对恶意或错误宿主实现的检测，包括回调遗漏、重复、跨线程、能力逃逸、提前通知及异常吞没。
 */
class ValidatedI18nUnitOfWorkTest {
    @Test
    void rejectsNullDependenciesAndActions() {
        assertThatNullPointerException().isThrownBy(() -> new ValidatedI18nUnitOfWork(null));
        var work = new ValidatedI18nUnitOfWork(new InMemoryI18nUnitOfWork());
        assertThatNullPointerException().isThrownBy(() -> work.readRuntime(null));
        assertThatNullPointerException().isThrownBy(() -> work.readManagement(null));
        assertThatNullPointerException().isThrownBy(() -> work.writeManagement(null));
    }

    @Test
    void rejectsMissingCallbackAndReplacedResult() {
        var missing = new ValidatedI18nUnitOfWork(new InMemoryI18nUnitOfWork() {
            @Override
            public <T> T readRuntime(Function<I18nReadStore, T> action) {
                return null;
            }
        });
        assertThatThrownBy(() -> missing.readRuntime(store -> null))
                .isInstanceOf(I18nUnitOfWorkContractException.class);
        var replaced = new ValidatedI18nUnitOfWork(new InMemoryI18nUnitOfWork() {
            @Override
            public <T> T readRuntime(Function<I18nReadStore, T> action) {
                action.apply(mock(I18nReadStore.class));
                return null;
            }
        });
        assertThatThrownBy(() -> replaced.readRuntime(store -> "result"))
                .isInstanceOf(I18nUnitOfWorkContractException.class);
    }

    @Test
    void rejectsDuplicateCallbackBeforeSecondUserInvocation() {
        var count = new AtomicInteger();
        var work = new ValidatedI18nUnitOfWork(new InMemoryI18nUnitOfWork() {
            @Override
            public <T> T readRuntime(Function<I18nReadStore, T> action) {
                var result = action.apply(mock(I18nReadStore.class));
                try {
                    action.apply(mock(I18nReadStore.class));
                } catch (I18nUnitOfWorkContractException ignored) {
                    // 恶意吞掉第二次调用异常，也不能报告成功。
                }
                return result;
            }
        });
        assertThatThrownBy(() -> work.readRuntime(store -> count.incrementAndGet()))
                .isInstanceOf(I18nUnitOfWorkContractException.class);
        assertThat(count.get()).isEqualTo(1);
    }

    @Test
    void rejectsCallbackDeferredUntilAfterReturn() {
        var deferred = new AtomicReference<Runnable>();
        var work = new ValidatedI18nUnitOfWork(new InMemoryI18nUnitOfWork() {
            @Override
            public <T> T readRuntime(Function<I18nReadStore, T> action) {
                deferred.set(() -> action.apply(mock(I18nReadStore.class)));
                return null;
            }
        });
        var count = new AtomicInteger();
        assertThatThrownBy(() -> work.readRuntime(store -> count.incrementAndGet()))
                .isInstanceOf(I18nUnitOfWorkContractException.class);
        assertThatThrownBy(deferred.get()::run).isInstanceOf(I18nUnitOfWorkContractException.class);
        assertThat(count.get()).isZero();
    }

    @Test
    void rejectsNullStoreAndContext() {
        var work = new ValidatedI18nUnitOfWork(new InMemoryI18nUnitOfWork() {
            @Override
            public <T> T readRuntime(Function<I18nReadStore, T> action) { return action.apply(null); }
            @Override
            public <T> T readManagement(Function<I18nManagementQueryStore, T> action) { return action.apply(null); }
            @Override
            public <T> T writeManagement(Function<I18nWriteContext, T> action) { return action.apply(null); }
        });
        assertThatThrownBy(() -> work.readRuntime(store -> null)).isInstanceOf(I18nUnitOfWorkContractException.class);
        assertThatThrownBy(() -> work.readManagement(store -> null)).isInstanceOf(I18nUnitOfWorkContractException.class);
        assertThatThrownBy(() -> work.writeManagement(tx -> null)).isInstanceOf(I18nUnitOfWorkContractException.class);

        var nullStore = new ValidatedI18nUnitOfWork(new InMemoryI18nUnitOfWork() {
            @Override
            public <T> T writeManagement(Function<I18nWriteContext, T> action) {
                return action.apply(mock(I18nWriteContext.class));
            }
        });
        assertThatThrownBy(() -> nullStore.writeManagement(tx -> null)).isInstanceOf(I18nUnitOfWorkContractException.class);
    }

    @Test
    void rejectsUseOfEscapedCapabilities() {
        var work = new ValidatedI18nUnitOfWork(new InMemoryI18nUnitOfWork());
        var runtime = work.readRuntime(store -> store);
        var query = work.readManagement(store -> store);
        var context = work.writeManagement(tx -> tx);
        var writer = work.writeManagement(I18nWriteContext::store);
        assertThatThrownBy(runtime::findEnabledMessages).isInstanceOf(I18nUnitOfWorkContractException.class);
        assertThatThrownBy(query::findAllMessages).isInstanceOf(I18nUnitOfWorkContractException.class);
        assertThatThrownBy(context::store).isInstanceOf(I18nUnitOfWorkContractException.class);
        assertThatThrownBy(() -> context.afterCommit(() -> {})).isInstanceOf(I18nUnitOfWorkContractException.class);
        assertThatThrownBy(writer::findAllMessages).isInstanceOf(I18nUnitOfWorkContractException.class);
    }

    @Test
    void rejectsCrossThreadStoreUseEvenWhenUserCatchesIt() {
        var work = new ValidatedI18nUnitOfWork(new InMemoryI18nUnitOfWork());
        var executor = Executors.newSingleThreadExecutor();
        try {
            assertThatThrownBy(() -> work.readRuntime(store -> {
                var future = executor.submit(store::findEnabledMessages);
                try {
                    future.get(5, TimeUnit.SECONDS);
                    throw new AssertionError("expected failure");
                } catch (ExecutionException exception) {
                    assertThat(exception.getCause()).isInstanceOf(I18nUnitOfWorkContractException.class);
                } catch (InterruptedException | TimeoutException exception) {
                    throw new AssertionError(exception);
                }
                return null;
            })).isInstanceOf(I18nUnitOfWorkContractException.class);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void rejectsEarlyAfterCommitWithoutInvokingPublisher() {
        var count = new AtomicInteger();
        var work = new ValidatedI18nUnitOfWork(new InMemoryI18nUnitOfWork() {
            @Override
            public <T> T writeManagement(Function<I18nWriteContext, T> action) {
                var context = mock(I18nWriteContext.class);
                when(context.store()).thenReturn(mock(I18nManagementStore.class));
                doAnswer(invocation -> {
                    invocation.<Runnable>getArgument(0).run();
                    return null;
                }).when(context).afterCommit(any(Runnable.class));
                return action.apply(context);
            }
        });
        assertThatThrownBy(() -> work.writeManagement(tx -> {
            tx.afterCommit(count::incrementAndGet);
            return null;
        })).isInstanceOf(I18nUnitOfWorkContractException.class);
        assertThat(count.get()).isZero();
    }

    @Test
    void detectsSwallowedCallbackFailureAndPreservesOriginal() {
        var failure = new IllegalStateException("callback failed");
        var work = new ValidatedI18nUnitOfWork(new InMemoryI18nUnitOfWork() {
            @Override
            public <T> T readRuntime(Function<I18nReadStore, T> action) {
                try { return action.apply(mock(I18nReadStore.class)); }
                catch (IllegalStateException ignored) { return null; }
            }
        });
        assertThatThrownBy(() -> work.readRuntime(store -> { throw failure; })).isSameAs(failure);
    }

    @Test
    void contractViolationInsideWriteRollsBackEvenIfCaughtByCallback() {
        var raw = new InMemoryI18nUnitOfWork() {
            @Override
            protected I18nManagementStore managementStore(I18nManagementStore store) {
                var bad = mock(I18nManagementStore.class);
                doAnswer(invocation -> {
                    store.create(invocation.getArgument(0));
                    return null; // 真正暂存写入，但返回非法结果。
                }).when(bad).create(any());
                return bad;
            }
        };
        var work = new ValidatedI18nUnitOfWork(raw);
        var aggregate = I18nUnitOfWorkContract.aggregate("wms.stock", "Stock");
        assertThatThrownBy(() -> work.writeManagement(tx -> {
            try {
                tx.store().create(aggregate);
            } catch (I18nStoreContractException ignored) {
                // 防御层记录失败并在回调结束前重新抛出。
            }
            return null;
        })).isInstanceOf(I18nStoreContractException.class);
        assertThat(work.<java.util.List<com.everhaven.i18n.model.Versioned<I18nMessage>>>readManagement(store -> store.findAllMessages())).isEmpty();
    }
}
