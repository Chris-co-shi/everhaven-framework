package com.everhaven.i18n.model;

/**
 * 将数据快照与编辑版本组合，用于管理端的乐观并发控制。
 *
 * <p>版本是条件更新的预期值，不是持久化主键或审计时间。
 * 具体版本匹配、推进和冲突处理由存储适配器及工作单元保证。
 * 本记录仅承载数据，不执行校验、加锁或事务操作。</p>
 *
 * @param <T> 数据快照的类型
 * @param value 数据快照
 * @param version 该快照对应的编辑版本
 */
public record Versioned<T>(
        T value,
        long version
) {
}
