package com.everhaven.i18n.transaction;

import com.everhaven.i18n.store.I18nManagementStore;

/** 当前写工作单元的受限能力，不得在回调外或其他线程使用。 */
public interface I18nWriteContext {
    /**
     * 获取当前工作单元内的管理存储。
     *
     * @return 非空且仅在当前回调内有效的管理存储
     */
    I18nManagementStore store();

    /**
     * 注册实际最外层事务成功提交后的同步任务。
     * <p>回滚或提交失败不执行；加入外层事务的内层返回不等待最终提交。
     * 通知失败不得被报告为已提交写入失败，不得阻止其他任务。此契约不保证进程崩溃时可靠投递。</p>
     *
     * @param action 非空提交后任务
     */
    void afterCommit(Runnable action);
}
