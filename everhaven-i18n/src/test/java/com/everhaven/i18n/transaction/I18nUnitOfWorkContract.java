package com.everhaven.i18n.transaction;

import com.everhaven.i18n.model.*;
import com.everhaven.i18n.store.I18nManagementStore;
import com.everhaven.i18n.store.I18nStoreWriteException;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.*;

/**
 * 可复用的事务行为契约。子类必须为每个测试提供独立、空的 Owner 存储。
 * 宿主集成测试可复用此套件；真实适配器还应验证底层隔离级别及外部事务传播。
 */
public abstract class I18nUnitOfWorkContract {
    /**
     * 为当前测试提供独立、空的 Owner 工作单元。
     *
     * @return 待验证的工作单元实现
     */
    protected abstract I18nUnitOfWork newUnitOfWork();

    protected static I18nMessageAggregate aggregate(String key, String text) {
        return new I18nMessageAggregate(new I18nMessage(key, null),
                List.of(new I18nTranslation(key, "en-US", text)));
    }

    @Test
    void commitsWholeAggregateAndNotifiesOnlyAfterCommit() {
        var raw = newUnitOfWork();
        var work = new ValidatedI18nUnitOfWork(raw);
        var notifications = new AtomicInteger();
        var initial = aggregate("wms.stock", "Stock");
        var saved = work.writeManagement(tx -> {
            var result = tx.store().create(initial);
            tx.afterCommit(() -> {
                assertThat(work.<Optional<Versioned<I18nMessageAggregate>>>readManagement(store -> store.findAggregate("wms.stock"))).contains(result);
                notifications.incrementAndGet();
            });
            assertThat(notifications.get()).isZero();
            return result;
        });
        assertThat(saved.value()).isEqualTo(initial);
        assertThat(notifications.get()).isEqualTo(1);
        assertThat(work.<List<I18nTranslation>>readRuntime(store -> store.findTranslations(List.of("wms.stock"), List.of("en-US"))))
                .containsExactlyElementsOf(initial.translations());
    }

    @Test
    void rollsBackMultipleWritesAndDiscardsNotificationsOnFailure() {
        var work = new ValidatedI18nUnitOfWork(newUnitOfWork());
        var count = new AtomicInteger();
        var failure = new IllegalStateException("rollback");
        assertThatThrownBy(() -> work.writeManagement(tx -> {
            tx.store().create(aggregate("wms.first", "First"));
            tx.store().create(aggregate("wms.second", "Second"));
            tx.afterCommit(count::incrementAndGet);
            throw failure;
        })).isSameAs(failure);
        assertThat(work.<List<Versioned<I18nMessage>>>readManagement(store -> store.findAllMessages())).isEmpty();
        assertThat(count.get()).isZero();
    }

    @Test
    void joinsOuterWriteAndDefersNotificationUntilOutermostCommit() {
        var work = new ValidatedI18nUnitOfWork(newUnitOfWork());
        var count = new AtomicInteger();
        work.writeManagement(outer -> {
            work.writeManagement(inner -> {
                inner.store().create(aggregate("wms.stock", "Stock"));
                inner.afterCommit(count::incrementAndGet);
                return null;
            });
            assertThat(outer.store().findAggregate("wms.stock")).isPresent();
            assertThat(count.get()).isZero();
            return null;
        });
        assertThat(count.get()).isEqualTo(1);
        assertThat(work.<Optional<Versioned<I18nMessageAggregate>>>readManagement(store -> store.findAggregate("wms.stock"))).isPresent();
    }

    @Test
    void outerRollbackDiscardsSuccessfulInnerWriteAndNotification() {
        var work = new ValidatedI18nUnitOfWork(newUnitOfWork());
        var count = new AtomicInteger();
        var failure = new IllegalStateException("outer rollback");
        assertThatThrownBy(() -> work.writeManagement(outer -> {
            work.writeManagement(inner -> {
                inner.store().create(aggregate("wms.stock", "Stock"));
                inner.afterCommit(count::incrementAndGet);
                return null;
            });
            throw failure;
        })).isSameAs(failure);
        assertThat(work.<Optional<Versioned<I18nMessageAggregate>>>readManagement(store -> store.findAggregate("wms.stock"))).isEmpty();
        assertThat(count.get()).isZero();
    }

    @Test
    void caughtInnerWriteFailureStillMarksOuterRollbackOnly() {
        var work = new ValidatedI18nUnitOfWork(newUnitOfWork());
        assertThatThrownBy(() -> work.writeManagement(outer -> {
            outer.store().create(aggregate("wms.first", "First"));
            try {
                work.writeManagement(inner -> {
                    inner.store().create(aggregate("wms.second", "Second"));
                    throw new IllegalStateException("inner failed");
                });
            } catch (IllegalStateException expected) {
                // 外层捕获并不能恢复被标记的事务。
            }
            return null;
        })).isInstanceOf(RuntimeException.class);
        assertThat(work.<List<Versioned<I18nMessage>>>readManagement(store -> store.findAllMessages())).isEmpty();
    }

    @Test
    void rejectsWriteInsideReadOnlyScope() {
        var work = new ValidatedI18nUnitOfWork(newUnitOfWork());
        var invoked = new AtomicInteger();
        assertThatThrownBy(() -> work.readManagement(query -> {
            assertThat(query).isNotInstanceOf(I18nManagementStore.class);
            return work.writeManagement(tx -> {
                invoked.incrementAndGet();
                return tx.store().create(aggregate("wms.stock", "Stock"));
            });
        })).isInstanceOf(RuntimeException.class);
        assertThat(invoked.get()).isZero();
        assertThat(work.<List<Versioned<I18nMessage>>>readManagement(store -> store.findAllMessages())).isEmpty();
    }

    @Test
    void staleVersionDoesNotReplaceCurrentState() {
        var work = new ValidatedI18nUnitOfWork(newUnitOfWork());
        var initial = work.writeManagement(tx -> tx.store().create(aggregate("wms.stock", "Stock")));
        var updated = work.writeManagement(tx -> tx.store().replace(aggregate("wms.stock", "Updated"), initial.version()));
        assertThatThrownBy(() -> work.writeManagement(tx ->
                tx.store().replace(aggregate("wms.stock", "Stale"), initial.version())))
                .isInstanceOfSatisfying(I18nStoreWriteException.class,
                        e -> assertThat(e.reason()).isEqualTo(I18nStoreWriteException.Reason.VERSION_CONFLICT));
        assertThat(work.<Optional<Versioned<I18nMessageAggregate>>>readManagement(store -> store.findAggregate("wms.stock"))).contains(updated);
    }

    @Test
    void concurrentWritersWithSameVersionHaveExactlyOneWinner() throws Exception {
        var work = new ValidatedI18nUnitOfWork(newUnitOfWork());
        var initial = work.writeManagement(tx -> tx.store().create(aggregate("wms.stock", "Stock")));
        var ready = new CountDownLatch(2);
        var start = new CountDownLatch(1);
        var executor = Executors.newFixedThreadPool(2);
        try {
            Callable<Boolean> writer = () -> {
                ready.countDown();
                if (!start.await(5, TimeUnit.SECONDS)) throw new AssertionError("start timeout");
                try {
                    work.writeManagement(tx -> tx.store().replace(
                            aggregate("wms.stock", Thread.currentThread().getName()), initial.version()));
                    return true;
                } catch (I18nStoreWriteException failure) {
                    assertThat(failure.reason()).isEqualTo(I18nStoreWriteException.Reason.VERSION_CONFLICT);
                    return false;
                }
            };
            var first = executor.submit(writer);
            var second = executor.submit(writer);
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            assertThat(List.of(first.get(10, TimeUnit.SECONDS), second.get(10, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(true, false);
            assertThat(work.readManagement(store -> store.findAggregate("wms.stock")).orElseThrow().version())
                    .isGreaterThan(initial.version());
        } finally {
            start.countDown();
            executor.shutdownNow();
        }
    }

    @Test
    void runtimeReadSeesOneViewWhileAnotherWriterUpdates() throws Exception {
        var work = new ValidatedI18nUnitOfWork(newUnitOfWork());
        var initial = work.writeManagement(tx -> tx.store().create(aggregate("wms.stock", "Before")));
        var start = new CountDownLatch(1);
        var attemptingWrite = new CountDownLatch(1);
        var executor = Executors.newSingleThreadExecutor();
        try {
            var writer = executor.submit(() -> {
                if (!start.await(5, TimeUnit.SECONDS)) throw new AssertionError("start timeout");
                attemptingWrite.countDown();
                return work.writeManagement(tx -> tx.store().replace(
                        aggregate("wms.stock", "After"), initial.version()));
            });
            var observed = work.readRuntime(store -> {
                assertThat(store.findMessage("wms.stock")).isPresent();
                start.countDown();
                // 写入若被锁阻塞，短暂等待后继续；若支持并发提交，读取仍须保持旧快照。
                try {
                    if (!attemptingWrite.await(5, TimeUnit.SECONDS)) throw new AssertionError("writer timeout");
                    writer.get(300, TimeUnit.MILLISECONDS);
                } catch (TimeoutException expectedForBlockingAdapters) {
                    // 锁式适配器可阻塞写入。
                } catch (InterruptedException | ExecutionException failure) {
                    throw new AssertionError(failure);
                }
                return store.findTranslations(List.of("wms.stock"), List.of("en-US"));
            });
            assertThat(observed).containsExactlyElementsOf(initial.value().translations());
            writer.get(10, TimeUnit.SECONDS);
            assertThat(work.<List<I18nTranslation>>readRuntime(store -> store.findTranslations(List.of("wms.stock"), List.of("en-US"))))
                    .extracting(I18nTranslation::messageText).containsExactly("After");
        } finally {
            start.countDown();
            executor.shutdownNow();
        }
    }

    @Test
    void notificationFailureDoesNotTurnCommittedWriteIntoFailureOrSkipOtherTasks() {
        var work = new ValidatedI18nUnitOfWork(newUnitOfWork());
        var count = new AtomicInteger();
        var saved = work.writeManagement(tx -> {
            var result = tx.store().create(aggregate("wms.stock", "Stock"));
            tx.afterCommit(() -> { throw new IllegalStateException("publisher unavailable"); });
            tx.afterCommit(count::incrementAndGet);
            return result;
        });
        assertThat(count.get()).isEqualTo(1);
        assertThat(work.<Optional<Versioned<I18nMessageAggregate>>>readManagement(store -> store.findAggregate("wms.stock"))).contains(saved);
    }
}
