package com.everhaven.core.entity;

/**
 * 通用分页查询参数，页码从 1 开始。
 * <p>小于 1 的页码和页大小分别默认化为 1 和 10；不校验查询参数是否为空，
 * 不限制最大页大小。宿主负责业务参数校验与分页上限。记录本身不可重新赋值，
 * 但不保证 {@code params} 的深度不可变。</p>
 *
 * @param <T> 业务查询参数类型
 * @param params 业务查询参数，源码允许 {@code null}
 * @param pageNo 页码，小于 1 时使用 1
 * @param pageSize 每页条数，小于 1 时使用 10
 */
public record PageQuery<T>(
        T params,
        long pageNo,
        long pageSize
) {

    /**
     * 构造分页请求并纠正非正数分页参数。
     *
     * @param params 业务查询参数
     * @param pageNo 请求页码
     * @param pageSize 请求每页条数
     */
    public PageQuery {
        if (pageNo < 1) {
            pageNo = 1;
        }
        if (pageSize < 1) {
            pageSize = 10;
        }
    }
}
