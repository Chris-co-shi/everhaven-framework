package com.everhaven.i18n.model;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.*;

/**
 * 验证聚合内译文归属、语言唯一性、跨语言占位符一致性和不可变快照。
 */
class I18nMessageAggregateTest {
    private static final String KEY = "wms.stock";
    private final I18nMessage message = new I18nMessage(KEY, null);

    @Test
    void acceptsEmptyTranslationsAndDisabledMessage() {
        var disabled = new I18nMessage(KEY, null, false);
        var aggregate = new I18nMessageAggregate(disabled, List.of());
        assertThat(aggregate.message()).isEqualTo(disabled);
        assertThat(aggregate.translations()).isEmpty();
    }

    @Test
    void acceptsEqualPlaceholderSetsInDifferentOrderAndWithRepeatedPositions() {
        var zh = translation("zh-CN", "{0} 与 {1}，{0}");
        var en = translation("en-US", "{1} and {0}");
        var aggregate = new I18nMessageAggregate(message, List.of(zh, en));
        assertThat(aggregate.translations()).containsExactly(en, zh);
        assertThat(aggregate).isEqualTo(new I18nMessageAggregate(message, List.of(en, zh)));
    }

    @Test
    void acceptsMultipleTranslationsWithoutPlaceholders() {
        var aggregate = new I18nMessageAggregate(message,
                List.of(translation("en-US", "Stock"), translation("zh-CN", "库存")));
        assertThat(aggregate.translations()).hasSize(2);
    }

    @Test
    void copiesTranslationsAndDoesNotExposeMutableState() {
        var en = translation("en-US", "Stock");
        var source = new ArrayList<>(List.of(en));
        var aggregate = new I18nMessageAggregate(message, source);
        source.clear();
        assertThat(aggregate.translations()).containsExactly(en);
        assertThatThrownBy(() -> aggregate.translations().clear())
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void rejectsNullMessageCollectionAndElements() {
        assertThatNullPointerException().isThrownBy(() -> new I18nMessageAggregate(null, List.of()));
        assertThatNullPointerException().isThrownBy(() -> new I18nMessageAggregate(message, null));
        assertThatNullPointerException().isThrownBy(() ->
                new I18nMessageAggregate(message, Arrays.asList(translation("en-US", "Stock"), null)));
    }

    @Test
    void rejectsTranslationsBelongingToAnotherMessage() {
        assertThatIllegalArgumentException().isThrownBy(() -> new I18nMessageAggregate(message,
                List.of(new I18nTranslation("other.key", "en-US", "Stock"))));
    }

    @Test
    void rejectsDuplicateLocalesAfterNormalization() {
        assertThatIllegalArgumentException().isThrownBy(() -> new I18nMessageAggregate(message,
                List.of(translation("EN-us", "Stock"), translation("en-US", "Warehouse"))));
    }

    @Test
    void rejectsDifferentPlaceholderSetsEvenForDisabledMessages() {
        var translations = List.of(translation("en-US", "{0}"), translation("zh-CN", "{0} {1}"));
        assertThatIllegalArgumentException().isThrownBy(() -> new I18nMessageAggregate(message, translations));
        assertThatIllegalArgumentException().isThrownBy(() ->
                new I18nMessageAggregate(new I18nMessage(KEY, null, false), translations));
    }

    @Test
    void rejectsMixedEmptyAndNonEmptyPlaceholderSets() {
        assertThatIllegalArgumentException().isThrownBy(() -> new I18nMessageAggregate(message,
                List.of(translation("en-US", "Stock"), translation("zh-CN", "{0}"))));
    }

    private I18nTranslation translation(String locale, String text) {
        return new I18nTranslation(KEY, locale, text);
    }
}
