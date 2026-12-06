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

import dev.daymor.ultimanexus.kmp.client.KmpFailureKind
import dev.daymor.ultimanexus.kmp.client.messageKey
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Verifies the framework's own words are shipped, in every language, for every word the runtime shows. */
class FrameworkTranslationsTest {

    private val french = UiLanguage("fr", "Français")
    private val japanese = UiLanguage("ja", "日本語")

    @Test
    fun shouldOfferEnglishFrenchAndJapanese() {
        assertEquals(listOf("en", "fr", "ja"), FrameworkTranslations.catalogue.offered.map { it.tag })
    }

    @Test
    fun shouldTranslateEveryUiTextInFrenchAndJapanese() {
        listOf(french, japanese).forEach { language ->
            val keys = FrameworkTranslations.catalogue.keysOf(language)
            val missing = UiText.entries.filter { it.messageKey !in keys }

            assertTrue(missing.isEmpty(), "${language.tag} lacks ${missing.map { it.messageKey }}")
        }
    }

    @Test
    fun shouldTranslateEveryFailureInFrenchAndJapanese() {
        listOf(french, japanese).forEach { language ->
            val keys = FrameworkTranslations.catalogue.keysOf(language)
            val missing = KmpFailureKind.entries.map { it.messageKey() }.filter { it !in keys }

            assertTrue(missing.isEmpty(), "${language.tag} lacks $missing")
        }
    }

    // UiText holds the English next to its key for the screens; the bundle holds it for the server. They must say
    // the same thing, or an app shows two sentences for one word.
    @Test
    fun shouldAgreeWithTheEnglishEveryUiTextCarries() {
        val english = FrameworkTranslations.catalogue.resolverFor(null)

        UiText.entries.forEach { assertEquals(it.text, english.resolve(it.messageKey, "?"), it.messageKey) }
    }

    @Test
    fun shouldReadAWordInFrenchAndJapanese() {
        assertEquals("Enregistrer", FrameworkTranslations.catalogue.resolverFor(french).resolve(UiText.SAVE))
        assertEquals("保存", FrameworkTranslations.catalogue.resolverFor(japanese).resolve(UiText.SAVE))
    }

    @Test
    fun shouldFormatAPlaceholderWordInEachLanguage() {
        assertEquals(
            "Afficher 4 résultats",
            FrameworkTranslations.catalogue.resolverFor(french).format(UiText.FILTER_SHOW_RESULTS, 4),
        )
        assertEquals(
            "4件の結果を表示",
            FrameworkTranslations.catalogue.resolverFor(japanese).format(UiText.FILTER_SHOW_RESULTS, 4),
        )
    }
}
