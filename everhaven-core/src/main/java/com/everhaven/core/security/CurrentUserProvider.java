package com.everhaven.core.security;

import java.util.Optional;

/**
 * 提供当前调用的已认证用户，供业务用例和审计组件读取。
 *
 * @param <U> 由宿主定义的用户身份对象
 */
public interface CurrentUserProvider<U> {

    /**
     * 查找当前调用的用户。没有可信身份时返回空值。
     */
    Optional<U> find();

    /**
     * 获取当前用例所需的用户。缺少可信身份时按宿主的认证失败约定拒绝调用。
     */
    U require();
}
