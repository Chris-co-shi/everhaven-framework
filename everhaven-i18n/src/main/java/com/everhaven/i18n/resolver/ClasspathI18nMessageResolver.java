package com.everhaven.i18n.resolver;

import com.everhaven.core.i18n.I18nMessageResolver;
import com.everhaven.i18n.format.I18nMessageFormatter;
import com.everhaven.i18n.runtime.I18nFallbackPolicy;
import com.everhaven.i18n.runtime.LocalBaseLocalePolicy;
import com.everhaven.i18n.validation.I18nRules;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;

/**
 * 从类路径读取框架技术消息的解析器。
 * <p>构造时加载固定的 UTF-8 资源并构建不可变映射；不依赖存储、事务、网络或 JVM 默认语言。
 * 基础语言固定为 {@code zh-CN}，英文资源同时作为 {@code en} 的默认文本。</p>
 */
public final class ClasspathI18nMessageResolver implements I18nMessageResolver {
    private static final LocalBaseLocalePolicy LOCALES = new LocalBaseLocalePolicy("zh-CN");
    private final Map<String, Map<String, String>> messages;

    /**
     * 加载默认、简体中文和英文消息资源。
     *
     * @throws IllegalStateException 必需资源缺失、无法读取或存在非法内容
     */
    public ClasspathI18nMessageResolver() {
        var base = new HashMap<>(load("framework-messages.properties"));
        base.putAll(load("framework-messages_zh_CN.properties"));
        var english = load("framework-messages_en_US.properties");
        // 内置英文文本也作为英语语言级默认资源。
        messages = Map.of("zh-CN", Map.copyOf(base), "en-US", english, "en", english);
    }

    /**
     * {@inheritDoc}
     *
     * @param messageKey 消息键，查询时规范化
     * @param locale 请求语言，缺失或非法时回退基础语言
     * @param args 数字位置参数
     * @return 本地技术消息；找不到时返回原始键
     * @throws IllegalArgumentException 消息键非法
     * @throws NullPointerException 参数数组为空引用
     */
    @Override
    public String resolve(String messageKey, Locale locale, Object... args) {
        String key = I18nRules.messageKey(messageKey);
        Objects.requireNonNull(args, "args 不能为空");
        var selection = I18nFallbackPolicy.select(LOCALES, locale == null ? null : locale.toLanguageTag());
        return selection.findText(candidate -> messages.getOrDefault(candidate, Map.of()).get(key))
                .map(pattern -> I18nMessageFormatter.format(pattern,
                        Locale.forLanguageTag(selection.effectiveLocale()), args))
                .orElse(messageKey);
    }

    /**
     * 按 UTF-8 加载并校验单份消息资源。
     *
     * @param name 资源文件名
     * @return 不可变消息映射
     * @throws IllegalStateException 资源缺失或内容非法
     */
    private static Map<String, String> load(String name) {
        String path = "/i18n/" + name;
        var stream = ClasspathI18nMessageResolver.class.getResourceAsStream(path);
        if (stream == null) throw new IllegalStateException("缺少 Framework 国际化资源: " + path);
        var properties = new Properties();
        try (var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            properties.load(reader);
            var result = new HashMap<String, String>();
            for (String key : properties.stringPropertyNames()) {
                if (!I18nRules.messageKey(key).equals(key)) {
                    throw new IllegalArgumentException("资源消息键未规范化: " + key);
                }
                String text = I18nRules.translationText(properties.getProperty(key));
                I18nRules.placeholders(text);
                result.put(key, text);
            }
            return Map.copyOf(result);
        } catch (IOException | IllegalArgumentException exception) {
            throw new IllegalStateException("无法加载 Framework 国际化资源: " + path, exception);
        }
    }
}
