package com.everhaven.i18n.runtime;

import com.everhaven.i18n.validation.I18nRules;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

/**
 * Shared deterministic fallback: effective locale and its parents, then base locale and its parents.
 * No host JVM default, inferred script, or implicit region substitution.
 */
public final class I18nFallbackPolicy {
    private I18nFallbackPolicy() {}

    public static Selection select(I18nLocalePolicy policy, String requestedLocale) {
        Objects.requireNonNull(policy, "locale policy");
        String effective = checkedLocale("effectiveLocale", policy.effectiveLocale(requestedLocale));
        String base = checkedLocale("baseLocale", policy.baseLocale());
        var candidates = new LinkedHashSet<String>();
        addHierarchy(candidates, effective);
        addHierarchy(candidates, base);
        return new Selection(effective, List.copyOf(candidates));
    }

    /** A policy must return a canonical locale, not merely a normalizable one. */
    public static String checkedLocale(String method, String value) {
        try {
            if (I18nRules.localeCode(value).equals(value)) return value;
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException("I18nLocalePolicy." + method + " 返回非法语言", exception);
        }
        throw new IllegalStateException("I18nLocalePolicy." + method + " 返回未规范化语言");
    }

    /**
     * Base candidates affect every request; a language or script-level translation can affect
     * multiple descendant locales. In both cases conservatively invalidate all bundles.
     * A region-specific locale outside the base hierarchy affects only that locale.
     */
    public static boolean affectsAllLocales(String changedLocale, String baseLocale) {
        String changed = I18nRules.localeCode(changedLocale);
        var baseCandidates = new LinkedHashSet<String>();
        addHierarchy(baseCandidates, I18nRules.localeCode(baseLocale));
        return baseCandidates.contains(changed) || Locale.forLanguageTag(changed).getCountry().isEmpty();
    }

    private static void addHierarchy(LinkedHashSet<String> candidates, String tag) {
        Locale locale = Locale.forLanguageTag(tag);
        candidates.add(tag);
        if (!locale.getScript().isEmpty()) {
            candidates.add(locale.getLanguage() + "-" + locale.getScript());
        }
        candidates.add(locale.getLanguage());
    }

    /** One language decision, reused for every key in a read view. */
    public record Selection(String effectiveLocale, List<String> candidates) {
        public Selection {
            candidates = List.copyOf(candidates);
        }

        /** The lookup returns null only for absent translations; failures propagate. */
        public Optional<String> findText(Function<String, String> lookup) {
            Objects.requireNonNull(lookup, "lookup");
            for (String candidate : candidates) {
                String text = lookup.apply(candidate);
                if (text != null) return Optional.of(text);
            }
            return Optional.empty();
        }
    }
}
