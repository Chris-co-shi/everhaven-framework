package com.everhaven.i18n.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;

/**
 * 验证版本化值的非空约束与非负编辑版本。
 */
class VersionedTest {
    @Test
    void preservesNonNullValueAndNonNegativeVersion() {
        var message = new I18nMessage("wms.stock", null);
        var snapshot = new Versioned<>(message, 0);
        assertThat(snapshot.value()).isSameAs(message);
        assertThat(snapshot.version()).isZero();
        assertThat(new Versioned<>(message, Long.MAX_VALUE).version()).isEqualTo(Long.MAX_VALUE);
    }

    @Test
    void rejectsNullValueAndNegativeVersion() {
        assertThatNullPointerException().isThrownBy(() -> new Versioned<>(null, 0));
        assertThatIllegalArgumentException().isThrownBy(() -> new Versioned<>("text", -1));
    }
}
