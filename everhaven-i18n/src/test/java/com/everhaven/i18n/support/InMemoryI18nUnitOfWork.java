package com.everhaven.i18n.support;

import com.everhaven.i18n.model.*;
import com.everhaven.i18n.store.*;
import com.everhaven.i18n.transaction.I18nUnitOfWork;
import com.everhaven.i18n.transaction.I18nWriteContext;

import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Function;

import static com.everhaven.i18n.store.I18nStoreWriteException.Reason.*;

/**
 * 单 Owner 测试适配器：用锁串行化工作单元、复制状态暂存写入，
 * 在提交点原子发布，不作为生产存储实现。无真实数据库隔离/持久性保证。
 */
public class InMemoryI18nUnitOfWork implements I18nUnitOfWork {
    private final ReentrantLock lock = new ReentrantLock();
    private final ThreadLocal<Session> current = new ThreadLocal<>();
    private Map<String, Versioned<I18nMessageAggregate>> committed = Map.of();
    private RuntimeException nextCommitFailure;
    private final List<Throwable> notificationFailures = new CopyOnWriteArrayList<>();

    /**
     * 注入下一次最外层写工作单元的模拟提交失败。
     *
     * @param failure 在提交点抛出的异常
     * @throws NullPointerException 异常为空引用
     */
    public void failNextCommit(RuntimeException failure) {
        lock.lock();
        try {
            nextCommitFailure = Objects.requireNonNull(failure);
        } finally {
            lock.unlock();
        }
    }

    /**
     * 获取提交后任务失败的不可变记录。
     *
     * @return 通知失败列表
     */
    public List<Throwable> notificationFailures() {
        return List.copyOf(notificationFailures);
    }

    /**
     * 为测试提供管理存储替换点；真实暂存状态仍由工作单元管理。
     *
     * @param store 原始管理存储
     * @return 供写回调使用的管理存储
     */
    protected I18nManagementStore managementStore(I18nManagementStore store) {
        return store;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public <T> T readRuntime(Function<I18nReadStore, T> action) {
        Objects.requireNonNull(action);
        return execute(false, session -> {
            var view = new View(session, false);
            try {
                return action.apply(view);
            } finally {
                view.active = false;
            }
        });
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public <T> T readManagement(Function<I18nManagementQueryStore, T> action) {
        Objects.requireNonNull(action);
        return execute(false, session -> {
            var view = new View(session, false);
            try {
                return action.apply(view);
            } finally {
                view.active = false;
            }
        });
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public <T> T writeManagement(Function<I18nWriteContext, T> action) {
        Objects.requireNonNull(action);
        return execute(true, session -> {
            var view = new View(session, true);
            try {
                var store = managementStore(view);
                return action.apply(new I18nWriteContext() {
                    public I18nManagementStore store() {
                        view.check(true);
                        return store;
                    }

                    public void afterCommit(Runnable action) {
                        view.check(true);
                        session.tasks.add(Objects.requireNonNull(action));
                    }
                });
            } finally {
                view.active = false;
            }
        });
    }

    /**
     * 模拟工作单元生命周期：加入兼容的外层会话，或持锁复制并在提交点发布新状态。
     * <p>异常不发布暂存数据，通知在解绑会话与释放锁之后执行。</p>
     *
     * @param <T> 回调结果类型
     * @param write 是否为写工作单元
     * @param action 会话回调
     * @return 回调结果
     */
    private <T> T execute(boolean write, Function<Session, T> action) {
        var existing = current.get();
        if (existing != null) {
            if (write && (!existing.writable || existing.readDepth != 0)) {
                throw new IllegalStateException("不兼容的外层只读工作单元");
            }
            if (!write) existing.readDepth++;
            try {
                return action.apply(existing);
            } catch (RuntimeException | Error failure) {
                if (existing.writable) existing.rollbackOnly = true;
                throw failure;
            } finally {
                if (!write) existing.readDepth--;
            }
        }

        List<Runnable> notifications = List.of();
        T result;
        lock.lock();
        try {
            var session = new Session(write, new HashMap<>(committed));
            current.set(session);
            result = action.apply(session);
            if (write) {
                if (session.rollbackOnly) throw new IllegalStateException("工作单元已标记 rollback-only");
                if (nextCommitFailure != null) {
                    var failure = nextCommitFailure;
                    nextCommitFailure = null;
                    throw failure;
                }
                committed = Map.copyOf(session.state);
                notifications = List.copyOf(session.tasks);
            }
        } finally {
            current.remove();
            lock.unlock();
        }
        // 已提交且解绑事务；失败不改变写入结果，后续任务仍执行。
        for (var task : notifications) {
            try {
                task.run();
            } catch (RuntimeException | Error failure) {
                notificationFailures.add(failure);
            }
        }
        return result;
    }

    /**
     * 当前线程的模拟事务会话，保存暂存状态、提交后任务和回滚标记。
     */
    private static final class Session {
        final boolean writable;
        final Map<String, Versioned<I18nMessageAggregate>> state;
        final List<Runnable> tasks = new ArrayList<>();
        boolean rollbackOnly;
        int readDepth;

        Session(boolean writable, Map<String, Versioned<I18nMessageAggregate>> state) {
            this.writable = writable;
            this.state = state;
        }
    }

    /**
     * 绑定会话及线程的测试存储视图；通过检查限制读取和写入能力。
     */
    private final class View implements I18nReadStore, I18nManagementStore {
        private final Session session;
        private final boolean writable;
        private final Thread owner = Thread.currentThread();
        private boolean active = true;

        View(Session session, boolean writable) {
            this.session = session;
            this.writable = writable;
        }

        void check(boolean write) {
            if (Thread.currentThread() != owner || !active || current.get() != session) {
                throw new IllegalStateException("Store 已失效");
            }
            if (write && (!writable || !session.writable || session.readDepth != 0)) {
                throw new IllegalStateException("只读工作单元禁止写入");
            }
        }

        public Optional<Versioned<I18nMessageAggregate>> findAggregate(String key) {
            check(false);
            return Optional.ofNullable(session.state.get(key));
        }

        public List<Versioned<I18nMessage>> findAllMessages() {
            check(false);
            return session.state.values().stream()
                    .map(item -> new Versioned<>(item.value().message(), item.version())).toList();
        }

        public List<String> findDuplicateMessageKeys(String key, String locale, String text) {
            check(false);
            return session.state.values().stream()
                    .filter(item -> !item.value().message().messageKey().equals(key))
                    .flatMap(item -> item.value().translations().stream())
                    .filter(item -> item.localeCode().equals(locale) && item.messageText().equals(text))
                    .map(I18nTranslation::messageKey).sorted().toList();
        }

        public Versioned<I18nMessageAggregate> create(I18nMessageAggregate aggregate) {
            check(true);
            String key = aggregate.message().messageKey();
            if (session.state.containsKey(key)) throw new I18nStoreWriteException(DUPLICATE_KEY);
            var result = new Versioned<>(aggregate, 0);
            session.state.put(key, result);
            return result;
        }

        public Versioned<I18nMessageAggregate> replace(I18nMessageAggregate aggregate, long version) {
            check(true);
            String key = aggregate.message().messageKey();
            var previous = session.state.get(key);
            if (previous == null) throw new I18nStoreWriteException(NOT_FOUND);
            if (previous.version() != version) throw new I18nStoreWriteException(VERSION_CONFLICT);
            if (version == Long.MAX_VALUE) throw new I18nStoreWriteException(VERSION_EXHAUSTED);
            var result = new Versioned<>(aggregate, version + 1);
            session.state.put(key, result);
            return result;
        }

        public Optional<I18nMessage> findMessage(String key) {
            return findAggregate(key).map(item -> item.value().message());
        }

        public List<I18nMessage> findEnabledMessages() {
            check(false);
            return session.state.values().stream().map(item -> item.value().message())
                    .filter(I18nMessage::enabled).toList();
        }

        public List<I18nTranslation> findTranslations(Collection<String> keys, Collection<String> locales) {
            check(false);
            return session.state.values().stream().flatMap(item -> item.value().translations().stream())
                    .filter(item -> keys.contains(item.messageKey()) && locales.contains(item.localeCode())).toList();
        }
    }
}
