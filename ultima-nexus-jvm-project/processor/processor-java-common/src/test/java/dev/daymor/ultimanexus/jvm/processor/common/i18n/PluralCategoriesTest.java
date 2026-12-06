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

import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Pins the table of plural categories the build requires to the one the multiplatform runtime applies.
 *
 * <p>
 * The same table is pinned from the Kotlin side by {@code PluralRulesTest}; if one side changes and the other does not,
 * one of the two tests fails.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PluralCategoriesTest {

    /** The zero category. */
    private static final String ZERO = PluralCategories.ZERO;

    /** The one category. */
    private static final String ONE = PluralCategories.ONE;

    /** The two category. */
    private static final String TWO = PluralCategories.TWO;

    /** The few category. */
    private static final String FEW = PluralCategories.FEW;

    /** The many category. */
    private static final String MANY = PluralCategories.MANY;

    /** The other category. */
    private static final String OTHER = PluralCategories.OTHER;

    private static Set<String> required(final String tag) {

        return PluralCategories.required(tag).orElseThrow();
    }

    @Test
    void shouldRequireTheCategoriesOfEachLanguageFamily() {

        final Set<String> oneOther = Set.of(ONE, OTHER);
        final Set<String> slavic = Set.of(ONE, FEW, MANY, OTHER);
        final Map<String, Set<String>> expected = Map.of("ja", Set.of(OTHER), "en", oneOther, "fr", oneOther, "cs",
            Set.of(ONE, FEW, OTHER), "ru", slavic, "pl", slavic, "ar", Set.of(ZERO, ONE, TWO, FEW, MANY, OTHER));

        expected.forEach((tag, categories) -> assertThat(required(tag)).as(tag).isEqualTo(categories));
    }

    @Test
    void shouldReadOnlyThePrimarySubtag() {

        assertThat(required("fr-CA")).isEqualTo(required("fr"));
        assertThat(required("ZH-Hans")).isEqualTo(required("zh"));
    }

    @Test
    void shouldKnowNothingOfUnruledLanguage() {

        assertThat(PluralCategories.required("xx")).isEmpty();
    }

    @Test
    void shouldRecogniseCategoryNames() {

        assertThat(PluralCategories.names()).containsExactly(ZERO, ONE, TWO, FEW, MANY, OTHER);
        assertThat(PluralCategories.isCategory(FEW)).isTrue();
        assertThat(PluralCategories.isCategory("title")).isFalse();
    }
}
