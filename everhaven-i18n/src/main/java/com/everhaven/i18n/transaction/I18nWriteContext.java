package com.everhaven.i18n.transaction;

import com.everhaven.i18n.store.I18nManagementStore;

/**
 * 当前写工作单元的受限能力，不得在回调外或其他线程使用。
 */
public interface I18nWriteContext {
    /**
     * 返回当前 Owner、当前工作单元内的非空读写 Store。
     */
    I18nManagementStore store();

    /**
     * 注册非空提交后任务。仅在最外层实际提交成功后、该工作单元返回前同步执行一次，
     * 加入外层事务的内层调用返回不等待提交；发布器可自行交付事件。
     * 回滚或提交失败绝不执行；不得在注册时或写回调期间执行。
     * 通知失败须独立记录/补偿，不得作为已提交写入失败返回，
     * 且不得阻止其他已注册任务。此契约不保证进程崩溃时可靠投递。
     */
    void afterCommit(Runnable action);
}
