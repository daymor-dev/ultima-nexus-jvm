/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.kmp.frontend

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Verifies the CLDR cardinal plural rules the runtime applies, and the table the build checks bundles against. */
class PluralRulesTest {

    private fun forms(tag: String, vararg counts: Long) = counts.map { PluralRules.categoryOf(tag, it) }

    @Test
    fun shouldGiveEveryCountTheOtherFormInEastAsianLanguages() {
        listOf("ja", "zh", "ko").forEach { assertEquals(listOf("other", "other", "other"), forms(it, 0, 1, 2)) }
    }

    @Test
    fun shouldSeparateOneFromOtherInEnglishAndGerman() {
        assertEquals(listOf("other", "one", "other", "other"), forms("en", 0, 1, 2, 11))
        assertEquals(listOf("other", "one", "other"), forms("de", 0, 1, 5))
    }

    @Test
    fun shouldCountZeroAsOneInFrenchAndPortuguese() {
        assertEquals(listOf("one", "one", "other", "other"), forms("fr", 0, 1, 2, 100))
        assertEquals(listOf("one", "one", "other"), forms("pt", 0, 1, 2))
    }

    @Test
    fun shouldKeepManyForWholeMillionsInRomanceLanguages() {
        assertEquals(listOf("many", "other", "many"), forms("fr", 1_000_000, 1_000_001, 2_000_000))
        assertEquals(listOf("one", "many"), forms("es", 1, 1_000_000))
    }

    @Test
    fun shouldFollowTheRussianRules() {
        assertEquals(
            listOf("one", "few", "few", "many", "many", "many", "many", "one", "few", "many"),
            forms("ru", 1, 2, 4, 5, 11, 12, 20, 21, 22, 25),
        )
    }

    @Test
    fun shouldFollowThePolishRules() {
        assertEquals(listOf("one", "few", "many", "many", "few", "many"), forms("pl", 1, 2, 5, 12, 22, 100))
    }

    @Test
    fun shouldFollowTheCzechRules() {
        assertEquals(listOf("one", "few", "few", "other", "other"), forms("cs", 1, 2, 4, 5, 0))
    }

    @Test
    fun shouldFollowTheArabicRules() {
        assertEquals(
            listOf("zero", "one", "two", "few", "few", "many", "many", "other", "other"),
            forms("ar", 0, 1, 2, 3, 10, 11, 99, 100, 102),
        )
    }

    @Test
    fun shouldIgnoreTheSignOfACountAndTheRegionOfATag() {
        assertEquals("one", PluralRules.categoryOf("en-GB", -1))
        assertEquals("one", PluralRules.categoryOf("fr_CA", 1))
    }

    @Test
    fun shouldAnswerOtherForALanguageWithoutRules() {
        assertFalse(PluralRules.knows("xx"))
        assertNull(PluralRules.required("xx"))
        assertEquals("other", PluralRules.categoryOf("xx", 1))
    }

    // The build (PluralCategories.required, Java) and the runtime must agree on what a bundle has to provide; the
    // same table is asserted on the Java side by PluralCategoriesTest.
    @Test
    fun shouldRequireWhatTheBuildRequires() {
        val expected =
            mapOf(
                "ja" to setOf("other"),
                "en" to setOf("one", "other"),
                "fr" to setOf("one", "other"),
                "cs" to setOf("one", "few", "other"),
                "ru" to setOf("one", "few", "many", "other"),
                "pl" to setOf("one", "few", "many", "other"),
                "ar" to setOf("zero", "one", "two", "few", "many", "other"),
            )

        expected.forEach { (tag, categories) -> assertEquals(categories, PluralRules.required(tag), tag) }
    }

    // A bundle that provides exactly the required forms must be enough for every count below a million, otherwise
    // the build would accept a language that then falls back at runtime.
    @Test
    fun shouldNeverNeedAFormTheBuildDoesNotRequireBelowAMillion() {
        listOf("ja", "en", "de", "fr", "pt", "es", "it", "ru", "uk", "pl", "cs", "sk", "ar").forEach { tag ->
            val needed = PluralRules.required(tag)!!
            val produced =
                (0L until 1000L).map { PluralRules.categoryOf(tag, it) }.toSet() + PluralRules.categoryOf(tag, 999_999)

            assertTrue(needed.containsAll(produced), "$tag produces $produced but requires $needed")
        }
    }

    @Test
    fun shouldListEveryCategoryAsABundleSuffix() {
        assertEquals(listOf("zero", "one", "two", "few", "many", "other"), PluralRules.categories)
    }
}
