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
 * Immutable resolver for the framework's own UTF-8 technical messages.
 * No Store, transaction, network, or JVM default-locale dependency.
 */
public final class ClasspathI18nMessageResolver implements I18nMessageResolver {
    private static final LocalBaseLocalePolicy LOCALES = new LocalBaseLocalePolicy("zh-CN");
    private final Map<String, Map<String, String>> messages;

    public ClasspathI18nMessageResolver() {
        var base = new HashMap<>(load("framework-messages.properties"));
        base.putAll(load("framework-messages_zh_CN.properties"));
        var english = load("framework-messages_en_US.properties");
        // The packaged English text is also the language-level default for English requests.
        messages = Map.of("zh-CN", Map.copyOf(base), "en-US", english, "en", english);
    }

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
