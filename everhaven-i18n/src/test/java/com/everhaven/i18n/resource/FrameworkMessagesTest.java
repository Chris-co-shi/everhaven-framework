package com.everhaven.i18n.resource;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Properties;

import static org.assertj.core.api.Assertions.*;

/**
 * 验证框架技术消息资源可按 UTF-8 读取，各语言资源具有一致的键集合与非空译文。
 */
class FrameworkMessagesTest {
    @Test
    void bundledTranslationsHaveMatchingKeysAndNonBlankValues() throws IOException {
        var base = load("framework-messages.properties");
        var chinese = load("framework-messages_zh_CN.properties");
        var english = load("framework-messages_en_US.properties");

        assertThat(base.stringPropertyNames()).isNotEmpty();
        assertThat(chinese.stringPropertyNames()).containsExactlyInAnyOrderElementsOf(base.stringPropertyNames());
        assertThat(english.stringPropertyNames()).containsExactlyInAnyOrderElementsOf(base.stringPropertyNames());
        for (String key : base.stringPropertyNames()) {
            assertThat(base.getProperty(key)).as(key).isNotBlank();
            assertThat(chinese.getProperty(key)).as(key).isNotBlank();
            assertThat(english.getProperty(key)).as(key).isNotBlank();
        }
        assertThat(chinese.getProperty("framework.error.not_found")).isEqualTo("请求的资源不存在");
        assertThat(english.getProperty("framework.error.not_found")).isEqualTo("The requested resource does not exist");
    }

    private Properties load(String name) throws IOException {
        var stream = getClass().getResourceAsStream("/i18n/" + name);
        assertThat(stream).as(name).isNotNull();
        var properties = new Properties();
        try (var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            properties.load(reader);
        }
        return properties;
    }
}
