package com.everhaven.i18n.format;

import java.text.MessageFormat;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Shared syntax for plain-text messages: numeric position placeholders only; apostrophes
 * are literal. The effective request locale controls argument formatting.
 */
public final class I18nMessageFormatter {
    private static final Pattern PLACEHOLDER = Pattern.compile("\\{([0-9]+)}");

    private I18nMessageFormatter() {}

    public static Set<Integer> placeholders(String pattern) {
        return compile(pattern, Locale.ROOT).positions();
    }

    /** Empty arguments deliberately return the original template, without substitution. */
    public static String format(String pattern, Locale locale, Object... args) {
        Objects.requireNonNull(args, "args 不能为空");
        var compiled = compile(pattern, Objects.requireNonNull(locale, "locale 不能为空"));
        return args.length == 0 ? pattern : compiled.format().format(args);
    }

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
        // The JDK also enforces its supported argument-index range.
        return new Compiled(new MessageFormat(pattern.replace("'", "''"), locale), Set.copyOf(positions));
    }

    private record Compiled(MessageFormat format, Set<Integer> positions) {}
}
