package com.everhaven.i18n.transaction;

import com.everhaven.i18n.model.I18nMessage;
import com.everhaven.i18n.model.I18nMessageAggregate;
import com.everhaven.i18n.model.I18nTranslation;
import com.everhaven.i18n.model.Versioned;
import com.everhaven.i18n.store.*;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * 对宿主事务 SPI 的可观察约束进行防御。Store 校验在回调内部完成；
 * 不自行开启事务，也不能证明适配器真正提交或回滚。
 */
public final class ValidatedI18nUnitOfWork implements I18nUnitOfWork {
    private final I18nUnitOfWork delegate;

    /**
     * 包装宿主事务工作单元，不自行开启事务。
     *
     * @param delegate 宿主工作单元
     * @throws NullPointerException 工作单元为空引用
     */
    public ValidatedI18nUnitOfWork(I18nUnitOfWork delegate) {
        this.delegate = Objects.requireNonNull(delegate, "unitOfWork 不能为空");
    }

    /**
     * {@inheritDoc}
     *
     * @throws I18nUnitOfWorkContractException 可观察的工作单元契约违规
     */
    @Override
    public <T> T readRuntime(Function<I18nReadStore, T> action) {
        Objects.requireNonNull(action, "action 不能为空");
        var scope = new Scope<T>();
        return scope.execute(() -> delegate.readRuntime(store -> scope.run(() ->
                action.apply(new RuntimeView(scope, require(store, "runtime store"))))));
    }

    /**
     * {@inheritDoc}
     *
     * @throws I18nUnitOfWorkContractException 可观察的工作单元契约违规
     */
    @Override
    public <T> T readManagement(Function<I18nManagementQueryStore, T> action) {
        Objects.requireNonNull(action, "action 不能为空");
        var scope = new Scope<T>();
        return scope.execute(() -> delegate.readManagement(store -> scope.run(() ->
                action.apply(new QueryView(scope, new ValidatedI18nManagementQueryStore(
                        require(store, "management query store")))))));
    }

    /**
     * {@inheritDoc}
     *
     * @throws I18nUnitOfWorkContractException 可观察的工作单元或通知时序违规
     */
    @Override
    public <T> T writeManagement(Function<I18nWriteContext, T> action) {
        Objects.requireNonNull(action, "action 不能为空");
        var scope = new Scope<T>();
        return scope.execute(() -> delegate.writeManagement(context -> scope.run(() -> {
            var raw = require(context, "write context");
            var store = new WriteView(scope, require(raw.store(), "management store"));
            return action.apply(new I18nWriteContext() {
                @Override
                public I18nManagementStore store() {
                    scope.check();
                    return store;
                }

                @Override
                public void afterCommit(Runnable action) {
                    scope.call(() -> {
                        Objects.requireNonNull(action, "afterCommit action 不能为空");
                        var executed = new AtomicBoolean();
                        raw.afterCommit(() -> {
                            if (!scope.completed || scope.active) {
                                var failure = violation("afterCommit 在写回调成功结束前执行");
                                scope.record(failure);
                                throw failure;
                            }
                            if (!executed.compareAndSet(false, true)) {
                                throw violation("afterCommit 重复执行");
                            }
                            action.run();
                        });
                        return null;
                    });
                }
            });
        })));
    }

    private static <T> T require(T value, String name) {
        if (value == null) throw violation(name + " 不能为空");
        return value;
    }

    private static I18nUnitOfWorkContractException violation(String message) {
        return new I18nUnitOfWorkContractException(message);
    }

    /**
     * 单次回调作用域，记录所属线程、生命周期、首个失败及原始返回对象。
     * <p>不是事务管理器；只能检查可观察的回调契约，无法撤销宿主已经提交的写入。</p>
     *
     * @param <T> 回调结果类型
     */
    private static final class Scope<T> {
        private final Thread owner = Thread.currentThread();
        private volatile boolean entered;
        private volatile boolean closed;
        private volatile boolean active;
        private volatile boolean completed;
        private volatile Throwable failure;
        private T result;

        /**
         * 在所属线程执行唯一一次回调。
         *
         * @param action 回调任务
         * @return 原始回调结果
         * @throws I18nUnitOfWorkContractException 回调跨线程、重复或已结束
         */
        T run(Supplier<T> action) {
            if (Thread.currentThread() != owner || entered || closed) {
                var invalid = violation("工作单元回调必须在调用线程执行一次");
                record(invalid);
                throw invalid;
            }
            entered = true;
            active = true;
            try {
                result = action.get();
                rethrowFailure();
                completed = true;
                return result;
            } catch (RuntimeException | Error exception) {
                record(exception);
                throw exception;
            } finally {
                active = false;
            }
        }

        /**
         * 检查当前线程是否拥有有效的回调能力。
         *
         * @throws I18nUnitOfWorkContractException 能力失效或跨线程使用
         */
        void check() {
            if (Thread.currentThread() != owner || !active) {
                var invalid = violation("工作单元能力已失效或被跨线程使用");
                if (active) record(invalid);
                throw invalid;
            }
        }

        /**
         * 在有效作用域内执行存储或注册操作并记录失败。
         *
         * @param <R> 操作结果类型
         * @param action 受保护操作
         * @return 操作结果
         */
        <R> R call(Supplier<R> action) {
            check();
            try {
                rethrowFailure();
                return action.get();
            } catch (RuntimeException | Error exception) {
                record(exception);
                throw exception;
            }
        }

        /**
         * 保留首次可观察失败，避免后续异常掩盖。
         *
         * @param exception 观察到的失败
         */
        synchronized void record(Throwable exception) {
            if (failure == null) failure = exception;
        }

        /**
         * 重新抛出已经记录的运行时异常或错误。
         */
        void rethrowFailure() {
            if (failure instanceof RuntimeException exception) throw exception;
            if (failure instanceof Error error) throw error;
        }

        /**
         * 执行宿主工作单元并在结束时关闭作用域。
         *
         * @param invocation 宿主调用
         * @return 验证后的原回调结果
         */
        T execute(Supplier<T> invocation) {
            try {
                return finish(invocation.get());
            } finally {
                closed = true;
            }
        }

        /**
         * 核对宿主确实执行了回调并返回同一个结果对象。
         *
         * @param returned 宿主返回值
         * @return 经验证的返回值
         * @throws I18nUnitOfWorkContractException 回调未完成或结果被替换
         */
        private T finish(T returned) {
            rethrowFailure();
            if (!entered || !completed || returned != result) {
                throw violation("宿主未正确执行回调或替换了回调结果");
            }
            return returned;
        }
    }

    /**
     * 绑定当前作用域的运行时只读存储防御视图。
     */
    private static final class RuntimeView implements I18nReadStore {
        private final Scope<?> scope;
        private final I18nReadStore store;

        RuntimeView(Scope<?> scope, I18nReadStore store) {
            this.scope = scope;
            this.store = new ValidatedI18nReadStore(store);
        }

        public Optional<I18nMessage> findMessage(String key) {
            return scope.call(() -> store.findMessage(key));
        }

        public List<I18nMessage> findEnabledMessages() {
            return scope.call(store::findEnabledMessages);
        }

        public List<I18nTranslation> findTranslations(Collection<String> keys, Collection<String> locales) {
            return scope.call(() -> store.findTranslations(keys, locales));
        }
    }

    /**
     * 绑定当前作用域的管理查询防御视图。
     */
    private static class QueryView implements I18nManagementQueryStore {
        final Scope<?> scope;
        private final I18nManagementQueryStore queries;

        QueryView(Scope<?> scope, I18nManagementQueryStore queries) {
            this.scope = scope;
            this.queries = queries;
        }

        public Optional<Versioned<I18nMessageAggregate>> findAggregate(String key) {
            return scope.call(() -> queries.findAggregate(key));
        }

        public List<Versioned<I18nMessage>> findAllMessages() {
            return scope.call(queries::findAllMessages);
        }

        public List<String> findDuplicateMessageKeys(String key, String locale, String text) {
            return scope.call(() -> queries.findDuplicateMessageKeys(key, locale, text));
        }
    }

    /**
     * 在管理查询视图上增加受作用域保护的聚合写入能力。
     */
    private static final class WriteView extends QueryView implements I18nManagementStore {
        private final I18nManagementStore store;

        WriteView(Scope<?> scope, I18nManagementStore raw) {
            this(scope, new ValidatedI18nManagementStore(raw));
        }

        private WriteView(Scope<?> scope, ValidatedI18nManagementStore store) {
            super(scope, store);
            this.store = store;
        }

        public Versioned<I18nMessageAggregate> create(I18nMessageAggregate aggregate) {
            return scope.call(() -> store.create(aggregate));
        }

        public Versioned<I18nMessageAggregate> replace(I18nMessageAggregate aggregate, long version) {
            return scope.call(() -> store.replace(aggregate, version));
        }
    }
}
