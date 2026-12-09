package com.everhaven.core.entity;

import com.everhaven.core.error.InvalidPageQueryException;

/**
 * 平台统一分页用例请求。
 *
 * <p>该类型位于 Core 边界，只表达业务查询参数、页码和每页条数，不依赖 HTTP、Spring 或 MyBatis。
 * Controller 与 Application 使用同一个强类型 {@code PageQuery<XxxPageParams>} 传递分页用例，避免过滤条件
 * 以裸参数形式在分层之间扩散。调用方可以在执行查询前提供页大小和偏移量上限。</p>
 *
 * <p>记录类型不可变且线程安全；构造失败不会产生数据库或其他外部基础设施副作用。</p>
 *
 * @param params   强类型业务查询参数；没有过滤条件时可传空参数对象
 * @param pageNo   从 1 开始的页码
 * @param pageSize 大于零的每页条数
 * @param <T>      业务查询参数类型
 */
public record PageQuery<T>(
        T params,
        long pageNo,
        long pageSize
) {

    /**
     * 校验页码和每页条数的下限。
     *
     * @throws InvalidPageQueryException 页码或每页条数小于 1
     */
    public PageQuery {
        if (pageNo < 1) {
            throw new InvalidPageQueryException("页码必须从 1 开始");
        }
        if (pageSize < 1) {
            throw new InvalidPageQueryException("每页条数必须大于 0");
        }
    }

    /**
     * 校验调用方为当前查询指定的上限，偏移量表示查询要跳过的记录数。
     *
     * @param maxPageSize 允许的最大每页条数
     * @param maxOffset 允许跳过的最大记录数
     * @throws InvalidPageQueryException 每页条数或偏移量超出上限
     */
    public void validateLimits(long maxPageSize, long maxOffset) {
        if (pageSize > maxPageSize) {
            throw new InvalidPageQueryException("每页条数不能超过 " + maxPageSize);
        }
        // 先除再比较，避免直接相乘导致 long 溢出。
        if (pageNo - 1 > Math.floorDiv(maxOffset, pageSize)) {
            throw new InvalidPageQueryException("页码超出查询范围");
        }
    }
}
