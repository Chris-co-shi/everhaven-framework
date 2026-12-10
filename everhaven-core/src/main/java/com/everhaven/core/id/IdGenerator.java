package com.everhaven.core.id;

/**
 * 为技术主键的基础设施提供稳定字符串 ID。
 */
@FunctionalInterface
public interface IdGenerator {
    /**
     * 生成新的技术标识。
     *
     * @return 新生成的十进制字符串 ID
     */
    String nextId();
}
