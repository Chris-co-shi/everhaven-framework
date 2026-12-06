package com.everhaven.i18n.format;

import java.text.MessageFormat;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 统一的纯文本消息格式化工具。
 * <p>仅支持数字位置占位符，例如 {@code {0}}；单引号作为字面字符处理。
 * 使用 JDK {@link java.text.MessageFormat}，每次调用创建独立实例，不共享可变格式化器。</p>
 */
public final class I18nMessageFormatter {
    private static final Pattern PLACEHOLDER = Pattern.compile("\\{([0-9]+)}");

    private I18nMessageFormatter() {}

    /**
     * 解析并校验占位符语法。
     *
     * @param pattern 消息模板
     * @return 不可变、去重的位置编号集合
     * @throws NullPointerException 模板为空引用
     * @throws IllegalArgumentException 占位符语法或编号非法
     */
    public static Set<Integer> placeholders(String pattern) {
        return compile(pattern, Locale.ROOT).positions();
    }

    /**
     * 按有效请求语言格式化消息；无参数时仍校验模板并原样返回。
     *
     * @param pattern 消息模板
     * @param locale 有效请求语言
     * @param args 位置参数数组
     * @return 格式化文本或原始模板
     * @throws NullPointerException 模板、语言或参数数组为空引用
     * @throws IllegalArgumentException 占位符语法或编号非法
     */
    public static String format(String pattern, Locale locale, Object... args) {
        Objects.requireNonNull(args, "args 不能为空");
        var compiled = compile(pattern, Objects.requireNonNull(locale, "locale 不能为空"));
        return args.length == 0 ? pattern : compiled.format().format(args);
    }

    /**
     * 解析占位符并构造当前调用独占的格式化器。
     *
     * @param pattern 消息模板
     * @param locale 格式化语言
     * @return 编译结果及位置编号
     * @throws IllegalArgumentException 占位符语法或编号非法
     */
    private static Compiled compile(String pattern, Locale locale) {
        Objects.requireNonNull(pattern, "pattern 不能为空");
        var positions = new LinkedHashSet<Integer>();
        var matcher = PLACEHOLDER.matcher(pattern);
        while (matcher.find()) {
            positions.add(Integer.parseInt(matcher.group(1)));
        }
        String remainder = PLACEHOLDER.matcher(pattern).replaceAll("");
        if (remainder.indexOf('{') >= 0 || remainder.indexOf('}') >= 0) {
            throw new IllegalArgumentException("placeholder 只支持 {0}、{1} 等数字位置格式");
        }
        // JDK 同时验证受支持的参数索引范围。
        return new Compiled(new MessageFormat(pattern.replace("'", "''"), locale), Set.copyOf(positions));
    }

    /**
     * 单次编译结果。
     *
     * @param format 当前调用独占的格式化器
     * @param positions 不可变位置编号集合
     */
    private record Compiled(MessageFormat format, Set<Integer> positions) {}
}
