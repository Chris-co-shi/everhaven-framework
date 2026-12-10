package com.everhaven.i18n.runtime;

/**
 * Runtime Locale 回退与管理写入校验的宿主策略。
 *
 * <p>System 可以检查本地 SupportedLocale；其他 Owner 只校验 BCP 47 格式，
 * 并使用本地配置的 base Locale。调用不得每次远程请求 System。实例必须线程安全；一次语言决策期间配置应保持一致。
 * effectiveLocale 选择实际请求语言，具体译文候选由 I18nFallbackPolicy 决定。
 * 宿主修改语言策略时应另行使全部缓存 Bundle 失效。</p>
 */
public interface I18nLocalePolicy {
    /**
     * 校验管理端写入语言。
     *
     * @param localeCode 待校验语言标签
     * @return 规范化且允许保存的语言标签
     * @throws IllegalArgumentException 输入语言非法或不受支持
     */
    String requireLocale(String localeCode);

    /**
     * 确定运行时请求实际采用的语言。
     *
     * @param requestedLocale 原始请求语言，可为空或非法
     * @return 规范化的有效语言
     */
    String effectiveLocale(String requestedLocale);

    /**
     * 获取当前 Owner 的基础回退语言。
     *
     * @return 规范化基础语言标签
     */
    String baseLocale();
}
