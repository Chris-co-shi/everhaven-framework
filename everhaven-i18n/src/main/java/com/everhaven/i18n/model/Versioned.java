package com.everhaven.i18n.model;

import com.everhaven.i18n.validation.I18nRules;

import java.util.Objects;

/**
 * 管理端的数据及编辑版本。仅承载版本化值，不提供加锁、事务或深拷贝。
 * 版本匹配与推进由存储适配器及工作单元保证。
 *
 * @param <T> 数据类型
 * @param value 非空数据（调用方应提供不可变快照）
 * @param version 非负编辑版本
 */
public record Versioned<T>(T value, long version) {
    /**
     * 构造带版本的值，不执行存储层并发控制。
     *
     * @param value 非空快照
     * @param version 非负编辑版本
     * @throws NullPointerException 值为空引用
     * @throws IllegalArgumentException 版本为负数
     */
    public Versioned {
        Objects.requireNonNull(value, "value 不能为空");
        version = I18nRules.version(version);
    }
}
