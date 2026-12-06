package com.everhaven.i18n.validation;

import com.everhaven.i18n.format.I18nMessageFormatter;
import java.util.IllformedLocaleException;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 各 Owner 共用的稳定键、Locale 与纯文本规则。
 *
 * <p>规则只做无状态输入校验，不访问数据库或业务服务，因而可并发复用。Owner 由注入的
 * 本地 Store 确定，不进入 Key。</p>
 */
public final class I18nRules {
    private static final Pattern MESSAGE_KEY = Pattern.compile(
            "^[a-z][a-z0-9]*(?:[._-][a-z0-9]+)*$");
    private static final Pattern LOCALE = Pattern.compile(
            "^[a-z]{2,3}(?:-[A-Z][a-z]{3})?(?:-(?:[A-Z]{2}|[0-9]{3}))?$");

    private I18nRules() {
    }

    /**
     * 校验消息键并使用固定语言环境转换为小写。
     *
     * @param value 原始消息键
     * @return 规范化的稳定消息键
     * @throws IllegalArgumentException 输入为空、非 ASCII、含空白、格式非法或超长
     */
    public static String messageKey(String value) {
        if (value == null || value.isBlank() || value.length() > 160
                || !value.equals(value.strip()) || value.chars().anyMatch(ch -> ch > 127 || Character.isWhitespace(ch))) {
            throw new IllegalArgumentException("messageKey 不得为空、含空白或超过 160 个字符");
        }
        String normalized = value.toLowerCase(Locale.ROOT);
        if (!MESSAGE_KEY.matcher(normalized).matches()) {
            throw new IllegalArgumentException("messageKey 仅允许 ASCII 小写字母、数字及 . _ - 分段");
        }
        return normalized;
    }

    /**
     * 严格解析语言标签，再校验本模块支持的格式范围。
     *
     * @param value 原始 BCP 47 语言标签
     * @return 规范大小写后的语言标签
     * @throws IllegalArgumentException 语言标签非法或超出支持范围
     */
    public static String localeCode(String value) {
        String raw = required(value, "localeCode", 35);
        String normalized;
        try {
            normalized = new Locale.Builder().setLanguageTag(raw).build().toLanguageTag();
        } catch (IllformedLocaleException exception) {
            throw new IllegalArgumentException("localeCode 必须是合法的 BCP 47 Tag", exception);
        }
        if ("und".equals(normalized) || !LOCALE.matcher(normalized).matches()) {
            throw new IllegalArgumentException("localeCode 必须是受支持格式的 BCP 47 Tag");
        }
        return normalized;
    }

    /**
     * 规范化可选翻译上下文。
     *
     * @param value 原始上下文
     * @return 去除首尾空白后的上下文，空白或空引用时返回 {@code null}
     * @throws IllegalArgumentException 上下文超长或含非法控制字符
     */
    public static String context(String value) {
        return value == null || value.isBlank() ? null : required(value, "context", 1000);
    }

    /**
     * 校验管理端编辑版本。
     *
     * @param value 预期或当前版本
     * @return 非负版本
     * @throws IllegalArgumentException 版本为空引用或负数
     */
    public static long version(Long value) {
        if (value == null || value < 0) {
            throw new IllegalArgumentException("version 不能小于 0");
        }
        return value;
    }

    /**
     * 校验译文及数字位置占位符，使用与运行时相同的语法。
     *
     * @param value 原始译文模板
     * @return 去重且不可变的位置编号集合
     * @throws IllegalArgumentException 文本或占位符非法
     */
    public static Set<Integer> placeholders(String value) {
        return I18nMessageFormatter.placeholders(translationText(value));
    }

    /**
     * 校验非空单行纯文本，保留原始首尾空白和尖括号。
     * <p>文本不是可信 HTML；宿主必须按最终输出上下文进行转义。</p>
     *
     * @param value 原始译文
     * @return 未修改的原始文本
     * @throws IllegalArgumentException 文本为空白、超长或含 ISO 控制字符
     */
    public static String translationText(String value) {
        if (value == null || value.isBlank() || value.length() > 4096
                || value.codePoints().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("messageText 长度或内容非法");
        }
        return value;
    }

    /**
     * 校验并修剪必填字符串。
     *
     * @param value 原始字符串
     * @param field 字段名称，用于诊断
     * @param maxLength 修剪后允许的最大长度
     * @return 修剪后的字符串
     * @throws IllegalArgumentException 输入非法
     */
    private static String required(String value, String field, int maxLength) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " 不能为空");
        }
        String normalized = value.trim();
        if (normalized.length() > maxLength || value.codePoints().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException(field + " 长度或内容非法");
        }
        return normalized;
    }
}
