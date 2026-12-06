package com.everhaven.core.entity;

import java.util.List;
import java.util.Objects;
import java.util.function.Function;

/**
 * 与持久化技术无关的分页结果。
 * <p>记录列表在构造时复制为不可变列表；不校验分页元数据之间的一致性，
 * 也不复制列表内的可变对象。</p>
 *
 * @param <T> 记录类型
 * @param records 当前页记录
 * @param pageNo 当前页码
 * @param pageSize 每页条数
 * @param total 总记录数
 * @param totalPages 总页数
 */
public record PageResult<T>(
    List<T> records,
    long pageNo,
    long pageSize,
    long total,
    long totalPages
) {

    /**
     * 创建分页快照并复制记录列表。
     *
     * @param records 当前页记录
     * @param pageNo 当前页码
     * @param pageSize 每页条数
     * @param total 总记录数
     * @param totalPages 总页数
     * @throws NullPointerException 记录列表或元素为 {@code null}
     */
    public PageResult {
        records = List.copyOf(records);
    }

    /**
     * 转换当前页记录，保留原分页元数据。
     *
     * @param <R> 转换后的记录类型
     * @param mapper 单条记录映射函数
     * @return 转换后的分页结果
     * @throws NullPointerException 映射函数或转换结果元素为 {@code null}
     */
    public <R> PageResult<? extends R> map(Function<? super T, ? extends R> mapper) {
        Objects.requireNonNull(mapper, "mapper must not be null");
        return new PageResult<>(
            records.stream().map(mapper).toList(),
            pageNo,
            pageSize,
            total,
            totalPages
        );
    }
}
