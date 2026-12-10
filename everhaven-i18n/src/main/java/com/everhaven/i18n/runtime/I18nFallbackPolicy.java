package com.everhaven.i18n.runtime;

import com.everhaven.i18n.validation.I18nRules;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

/**
 * 统一、确定性的语言回退规则。
 * <p>依次使用有效语言及其父级、基础语言及其父级；去重且保留优先级。
 * 不使用 JVM 默认语言，不推断文字体系或自动替换地区。</p>
 */
public final class I18nFallbackPolicy {
    private I18nFallbackPolicy() {}

    /**
     * 生成一次请求的语言决策。
     *
     * @param policy 宿主语言策略
     * @param requestedLocale 原始请求语言
     * @return 有效语言与有序候选列表
     * @throws NullPointerException 策略为空引用
     * @throws IllegalStateException 策略返回非法或未规范化语言
     */
    public static Selection select(I18nLocalePolicy policy, String requestedLocale) {
        Objects.requireNonNull(policy, "locale policy");
        String effective = checkedLocale("effectiveLocale", policy.effectiveLocale(requestedLocale));
        String base = checkedLocale("baseLocale", policy.baseLocale());
        var candidates = new LinkedHashSet<String>();
        addHierarchy(candidates, effective);
        addHierarchy(candidates, base);
        return new Selection(effective, List.copyOf(candidates));
    }

    /**
     * 验证宿主策略返回规范化语言标签。
     *
     * @param method 策略方法名称，用于诊断
     * @param value 策略返回值
     * @return 原样返回已规范化的语言标签
     * @throws IllegalStateException 返回值非法或未规范化
     */
    public static String checkedLocale(String method, String value) {
        try {
            if (I18nRules.localeCode(value).equals(value)) return value;
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException("I18nLocalePolicy." + method + " 返回非法语言", exception);
        }
        throw new IllegalStateException("I18nLocalePolicy." + method + " 返回未规范化语言");
    }

    /**
     * 判断译文变更是否需要保守地使所有语言译文包失效。
     * <p>基础语言及其父级、语言或文字体系级译文可能被多个请求回退使用；
     * 非基础层级的地区译文仅影响该地区。</p>
     *
     * @param changedLocale 发生变化的语言标签
     * @param baseLocale 基础语言标签
     * @return 是否需要使全部语言失效
     * @throws IllegalArgumentException 语言标签非法
     */
    public static boolean affectsAllLocales(String changedLocale, String baseLocale) {
        String changed = I18nRules.localeCode(changedLocale);
        var baseCandidates = new LinkedHashSet<String>();
        addHierarchy(baseCandidates, I18nRules.localeCode(baseLocale));
        return baseCandidates.contains(changed) || Locale.forLanguageTag(changed).getCountry().isEmpty();
    }

    /**
     * 依次添加精确语言、文字体系父级及语言父级。
     *
     * @param candidates 保持插入顺序的候选集合
     * @param tag 已规范化语言标签
     */
    private static void addHierarchy(LinkedHashSet<String> candidates, String tag) {
        Locale locale = Locale.forLanguageTag(tag);
        candidates.add(tag);
        if (!locale.getScript().isEmpty()) {
            candidates.add(locale.getLanguage() + "-" + locale.getScript());
        }
        candidates.add(locale.getLanguage());
    }

    /**
     * 一次语言决策，可供同一次读取中的所有消息复用。
     *
     * @param effectiveLocale 有效请求语言
     * @param candidates 有序候选语言列表
     */
    public record Selection(String effectiveLocale, List<String> candidates) {
        /**
         * 复制候选语言列表，防止外部修改。
         *
         * @param effectiveLocale 有效请求语言
         * @param candidates 候选语言列表
         * @throws NullPointerException 列表或元素为空引用
         */
        public Selection {
            candidates = List.copyOf(candidates);
        }

        /**
         * 按候选优先级查找首个存在的译文。
         *
         * @param lookup 根据候选语言查找文本的函数，仅缺失时返回 {@code null}
         * @return 首个存在的译文；全部缺失时为空
         * @throws NullPointerException 查找函数为空引用
         */
        public Optional<String> findText(Function<String, String> lookup) {
            Objects.requireNonNull(lookup, "lookup");
            for (String candidate : candidates) {
                String text = lookup.apply(candidate);
                if (text != null) return Optional.of(text);
            }
            return Optional.empty();
        }
    }
}
