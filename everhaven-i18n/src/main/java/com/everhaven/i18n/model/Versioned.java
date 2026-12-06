package com.everhaven.i18n.model;

public record Versioned<T>(
        T value,
        long version
) {
}
