package com.everhaven.i18n.transaction;

import com.everhaven.i18n.store.I18nManagementQueryStore;
import com.everhaven.i18n.store.I18nReadStore;

import java.util.function.Function;

/**
 * 宿主提供的 Owner 级事务执行 SPI，不绑定数据库、ORM 或事务框架。
 *
 * <p>非空回调在调用线程同步执行一次（无法开启或加入工作单元时可以不执行）。
 * 不得重试、异步执行、吞掉回调异常或替换回调结果。回调可以返回 null；非空结果须返回原对象。
 * Store/Context 仅在对应回调执行期间有效，不得跨线程或逃逸使用。
 * 所有操作限定同一 Owner。读取使用一致性视图且禁止写入。
 * 实例必须支持多线程并发调用，单次回调及 Store/Context 不跨线程。</p>
 *
 * <p>加入兼容外层事务；隔离、只读属性或 Owner 不兼容时拒绝，
 * 不得静默降级或开启独立事务规避外层回滚。写入、返回值校验、
 * 通知注册在同一工作单元中执行。回调失败（RuntimeException/Error）
 * 必须回滚或标记外层 rollback-only；提交失败不得报告成功。</p>
 *
 * <p>若加入外层事务，返回仅表示回调完成，并非提交完成。
 * 真实原子性、隔离、外层事务属性以及通知提交时机由适配器实现并通过集成测试证明。</p>
 */
public interface I18nUnitOfWork {
    <T> T readRuntime(Function<I18nReadStore, T> action);

    <T> T readManagement(Function<I18nManagementQueryStore, T> action);

    <T> T writeManagement(Function<I18nWriteContext, T> action);
}
