package com.everhaven.i18n.resolver;

import java.util.Locale;

/**
 * 服务端错误消息的最小国际化解析契约。
 *
 * <p>该接口位于无 Web、数据库和 Spring 依赖的 Core 边界，使 MVC Exception Handler 与 Servlet Security
 * Filter Chain 可以复用完全一致的解析语义。实现方自行决定 classpath 或本服务数据库资源；本契约不统一数据
 * 所有权、不允许跨服务同步查询，也不承诺缓存。实现必须是线程安全的；资源不可用时按实现所属边界显式失败或
 * 回退到稳定 messageKey，不能改变稳定错误 code。</p>
 */
@FunctionalInterface
public interface I18nMessageResolver {

    /**
     * 解析稳定消息键对应的展示文本。
     * <p>实现应线程安全，不依赖宿主机默认语言；具体缺失与故障行为由实现契约规定。</p>
     *
     * @param messageKey 不本地化的稳定消息键
     * @param locale 请求语言，可为空时由实现决定默认策略
     * @param args 数字位置占位符参数
     * @return 展示文本，合法资源缺失时至少返回原始消息键
     */
    String resolve(String messageKey, Locale locale, Object... args);

}
