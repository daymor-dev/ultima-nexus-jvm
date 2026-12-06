/*
 * Copyright (C) 2025 daymor.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package dev.daymor.ultimanexus.jvm.processor.common.i18n;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The CLDR plural categories a language's bundle must provide.
 *
 * <p>
 * Mirrors {@code PluralRules.required} of the multiplatform runtime: the runtime chooses the form for a count, this
 * decides at build time whether a bundle has the forms the runtime will ask for. A test on each side pins both to the
 * same table, so they cannot drift apart.
 * </p>
 *
 * <p>
 * <em>Checked (November 2026):</em> the CLDR language plural rules chart. For whole counts below a million, French,
 * Portuguese, Spanish and Italian use {@code one} and {@code other} ({@code many} is for whole millions and optional);
 * Czech and Slovak use {@code one}, {@code few} and {@code other}; Russian, Ukrainian and Polish use {@code one},
 * {@code few}, {@code many} and {@code other}; Arabic uses all six; the East Asian languages use {@code other} only.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    TranslationAudit
 * @since  0.9.0
 */
public final class PluralCategories {

    /** The category of zero, in Arabic. */
    public static final String ZERO = "zero";

    /** The category of one, in the languages that single it out. */
    public static final String ONE = "one";

    /** The category of two, in Arabic. */
    public static final String TWO = "two";

    /** A small count, in the Slavic languages and Arabic. */
    public static final String FEW = "few";

    /** A large count, in the Slavic languages and Arabic. */
    public static final String MANY = "many";

    /** The category every language has. */
    public static final String OTHER = "other";

    /** Every category name, as a bundle key suffix. */
    private static final List<String> CATEGORY_NAMES = List.of(ZERO, ONE, TWO, FEW, MANY, OTHER);

    /** The categories each language needs, by primary language subtag. */
    private static final Map<String, Set<String>> BY_LANGUAGE = new HashMap<>();

    static {

        register(Set.of(OTHER), "ja", "zh", "ko", "vi", "th", "id", "ms");
        register(Set.of(ONE, OTHER), "en", "de", "nl", "sv", "nb", "da", "fi", "hu", "tr", "el", "bg", "ca", "eu", "fr",
            "pt", "es", "it");
        register(Set.of(ONE, FEW, OTHER), "cs", "sk");
        register(Set.of(ONE, FEW, MANY, OTHER), "ru", "uk", "pl");
        register(Set.copyOf(CATEGORY_NAMES), "ar");
    }

    private PluralCategories() {

        // Not instantiable
    }

    private static void register(final Set<String> categories, final String... languages) {

        for (final String language: languages) {

            BY_LANGUAGE.put(language, categories);
        }
    }

    /**
     * Every category name.
     *
     * @return the names, as bundle key suffixes.
     */
    public static List<String> names() {

        return CATEGORY_NAMES;
    }

    /**
     * Whether a word is a category name.
     *
     * @param  word the suffix of a key.
     * @return      {@code true} for {@code zero}, {@code one}, {@code two}, {@code few}, {@code many}, {@code other}.
     */
    public static boolean isCategory(final String word) {

        return CATEGORY_NAMES.contains(word);
    }

    /**
     * The categories a language must provide for a plural message.
     *
     * @param  tag a BCP 47 tag; only its primary subtag counts.
     * @return     the categories, empty when the language's rules are not known.
     */
    public static Optional<Set<String>> required(final String tag) {

        final String language = tag.split("-", 2)[0].toLowerCase(Locale.ROOT);

        return Optional.ofNullable(BY_LANGUAGE.get(language));
    }
}
