package com.everhaven.i18n.resolver;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;

import java.util.Locale;

import static org.assertj.core.api.Assertions.*;

/**
 * 验证本地 UTF-8 技术消息解析、英语父级回退、固定基础语言和 JVM 默认语言隔离。
 */
class ClasspathI18nMessageResolverTest {
    private final ClasspathI18nMessageResolver resolver = new ClasspathI18nMessageResolver();
    private static final String KEY = "framework.error.not_found";

    @Test
    void resolvesPackagedUtf8ResourcesAndNormalizesKey() {
        assertThat(resolver.resolve("FRAMEWORK.ERROR.NOT_FOUND", Locale.US))
                .isEqualTo("The requested resource does not exist");
        assertThat(resolver.resolve(KEY, Locale.SIMPLIFIED_CHINESE)).isEqualTo("请求的资源不存在");
    }

    @Test
    void supportsEnglishLanguageFallbackAndChineseBase() {
        assertThat(resolver.resolve(KEY, Locale.UK)).isEqualTo("The requested resource does not exist");
        assertThat(resolver.resolve(KEY, Locale.ENGLISH)).isEqualTo("The requested resource does not exist");
        assertThat(resolver.resolve(KEY, Locale.JAPAN)).isEqualTo("请求的资源不存在");
        assertThat(resolver.resolve(KEY, null)).isEqualTo("请求的资源不存在");
    }

    @Test
    @ResourceLock("java.util.Locale.default")
    void doesNotUseJvmDefaultLocale() {
        Locale original = Locale.getDefault();
        Locale display = Locale.getDefault(Locale.Category.DISPLAY);
        Locale format = Locale.getDefault(Locale.Category.FORMAT);
        try {
            Locale.setDefault(Locale.US);
            assertThat(resolver.resolve(KEY, Locale.JAPAN)).isEqualTo("请求的资源不存在");
        } finally {
            Locale.setDefault(original);
            Locale.setDefault(Locale.Category.DISPLAY, display);
            Locale.setDefault(Locale.Category.FORMAT, format);
        }
    }

    @Test
    void preservesUnknownOriginalKeyAndRejectsInvalidArguments() {
        assertThat(resolver.resolve("WMS.UNKNOWN", Locale.US)).isEqualTo("WMS.UNKNOWN");
        assertThatIllegalArgumentException().isThrownBy(() -> resolver.resolve(" ", Locale.US));
        assertThatNullPointerException().isThrownBy(() -> resolver.resolve(KEY, Locale.US, (Object[]) null));
    }
}
