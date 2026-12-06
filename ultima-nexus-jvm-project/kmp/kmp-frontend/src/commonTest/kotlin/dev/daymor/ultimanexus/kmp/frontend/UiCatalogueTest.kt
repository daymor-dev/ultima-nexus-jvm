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
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

/** Verifies the lookup chain, the layering over the framework's words and the plural and placeholder entry points. */
class UiCatalogueTest {

    private val english = UiLanguage("en", "English")
    private val french = UiLanguage("fr", "Français")
    private val japanese = UiLanguage("ja", "日本語")
    private val russian = UiLanguage("ru", "Русский")

    private enum class Word(override val text: String, override val messageKey: String) : UiWord {
        TITLE("Library", "app.library.title"),
        ONLY_ENGLISH("Only here", "app.library.only"),
        PLAYS("{0} plays", "app.history.plays"),
        RENAME("Rename {0} to {1}", "app.library.rename"),
    }

    private val catalogue =
        UiCatalogue(
            english,
            mapOf(
                english to
                    mapOf(
                        "app.library.title" to "Library",
                        "app.library.only" to "Only here",
                        "app.history.plays.one" to "{0} play",
                        "app.history.plays.other" to "{0} plays",
                        "app.library.rename" to "Rename {0} to {1}",
                    ),
                french to
                    mapOf(
                        "app.library.title" to "Bibliothèque",
                        "app.history.plays.one" to "{0} lecture",
                        "app.history.plays.other" to "{0} lectures",
                        "app.library.rename" to "Renommer « {0} » en « {1} »",
                    ),
                japanese to mapOf("app.library.title" to "ライブラリ", "app.history.plays.other" to "{0}回再生"),
                russian to
                    mapOf(
                        "app.history.plays.one" to "{0} воспроизведение",
                        "app.history.plays.few" to "{0} воспроизведения",
                        "app.history.plays.many" to "{0} воспроизведений",
                        "app.history.plays.other" to "{0} воспроизведения",
                    ),
            ),
        )

    @Test
    fun shouldOfferTheDefaultLanguageFirst() {
        assertEquals(listOf(english, french, japanese, russian), catalogue.offered)
    }

    @Test
    fun shouldResolveInTheLanguageAsked() {
        assertEquals("Bibliothèque", catalogue.resolverFor(french).resolve(Word.TITLE.messageKey, "?"))
        assertEquals("ライブラリ", catalogue.resolverFor(japanese).resolve(Word.TITLE.messageKey, "?"))
    }

    @Test
    fun shouldFallBackToTheDefaultLanguageForAKeyALanguageLacks() {
        assertEquals("Only here", catalogue.resolverFor(french).resolve(Word.ONLY_ENGLISH.messageKey, "?"))
    }

    @Test
    fun shouldFallBackToTheCallersTextForAKeyNobodyHas() {
        assertEquals("fallback", catalogue.resolverFor(french).resolve("app.unknown", "fallback"))
    }

    @Test
    fun shouldAnswerTheDefaultLanguageForNullOrAnUnknownLanguage() {
        assertEquals("Library", catalogue.resolverFor(null).resolve(Word.TITLE.messageKey, "?"))
        assertEquals("Library", catalogue.resolverFor(UiLanguage("de", "Deutsch")).resolve(Word.TITLE.messageKey, "?"))
    }

    @Test
    fun shouldResolveARegionalTagToItsLanguage() {
        assertEquals(
            "Bibliothèque",
            catalogue.resolverFor(UiLanguage("fr-CA", "Français")).resolve(Word.TITLE.messageKey, "?"),
        )
    }

    @Test
    fun shouldFormatAWordWithItsArguments() {
        assertEquals("Renommer « a » en « b »", catalogue.resolverFor(french).format(Word.RENAME, "a", "b"))
        assertEquals("Rename a to b", catalogue.resolverFor(null).format(Word.RENAME, "a", "b"))
    }

    @Test
    fun shouldPickThePluralFormOfTheLanguage() {
        val english = catalogue.resolverFor(null)
        val french = catalogue.resolverFor(french)

        assertEquals("1 play", english.plural(Word.PLAYS, 1))
        assertEquals("3 plays", english.plural(Word.PLAYS, 3))
        assertEquals("0 lecture", french.plural(Word.PLAYS, 0))
        assertEquals("5 lectures", french.plural(Word.PLAYS, 5))
        assertEquals("3回再生", catalogue.resolverFor(japanese).plural(Word.PLAYS, 3))
    }

    @Test
    fun shouldPickRussianFormsByTheirRules() {
        val strings = catalogue.resolverFor(russian)

        assertEquals("1 воспроизведение", strings.plural(Word.PLAYS, 1))
        assertEquals("3 воспроизведения", strings.plural(Word.PLAYS, 3))
        assertEquals("5 воспроизведений", strings.plural(Word.PLAYS, 5))
    }

    @Test
    fun shouldFallBackToTheDefaultLanguagesFormWhenALanguageLacksIt() {
        val partial =
            UiCatalogue(
                english,
                mapOf(
                    english to mapOf("app.history.plays.one" to "{0} play", "app.history.plays.other" to "{0} plays"),
                    french to emptyMap(),
                ),
            )

        assertEquals("1 play", partial.resolverFor(french).plural(Word.PLAYS, 1))
    }

    @Test
    fun shouldUseTheWordsOwnTextWhenNoFormIsTranslatedAnywhere() {
        assertEquals("4 plays", KmpTextResolverIdentity.plural(Word.PLAYS, 4))
    }

    @Test
    fun shouldLayAnApplicationOverTheFrameworkWordsOfEachLanguageItShips() {
        val framework =
            UiCatalogue(
                english,
                mapOf(
                    english to mapOf("ultima-nexus.ui.save" to "Save", "ultima-nexus.ui.back" to "Back"),
                    french to mapOf("ultima-nexus.ui.save" to "Enregistrer", "ultima-nexus.ui.back" to "Retour"),
                    UiLanguage("de", "Deutsch") to mapOf("ultima-nexus.ui.save" to "Speichern"),
                ),
            )
        val application =
            UiCatalogue(
                english,
                mapOf(
                    english to mapOf("app.library.title" to "Library"),
                    french to mapOf("app.library.title" to "Bibliothèque", "ultima-nexus.ui.back" to "Précédent"),
                ),
            )

        val combined = application.over(framework)
        val strings = combined.resolverFor(french)

        assertEquals(listOf(english, french), combined.offered)
        assertEquals("Enregistrer", strings.resolve("ultima-nexus.ui.save", "?"))
        assertEquals("Précédent", strings.resolve("ultima-nexus.ui.back", "?"))
        assertEquals("Bibliothèque", strings.resolve("app.library.title", "?"))
        assertEquals("Save", combined.resolverFor(null).resolve("ultima-nexus.ui.save", "?"))
    }

    // Switching language is providing another resolver; nothing needs restarting.
    @Test
    fun shouldFollowTheLanguageStateWhenTheUserSwitches() = runTest {
        val state = LanguageState(this, catalogue.offered, InMemoryPreferenceStore(), "en")
        val seen = mutableListOf<String>()

        seen += catalogue.resolverFor(state.language.value).resolve(Word.TITLE.messageKey, "?")
        state.choose(french)
        seen += catalogue.resolverFor(state.language.value).resolve(Word.TITLE.messageKey, "?")
        state.choose(japanese)
        seen += catalogue.resolverFor(state.language.value).resolve(Word.TITLE.messageKey, "?")

        assertEquals(listOf("Library", "Bibliothèque", "ライブラリ"), seen)
    }

    @Test
    fun shouldExposeEveryKeyALanguageHolds() {
        assertTrue("app.library.title" in catalogue.keysOf(french))
        assertTrue(catalogue.keysOf(UiLanguage("de", "Deutsch")).isEmpty())
    }
}

private val KmpTextResolverIdentity = dev.daymor.ultimanexus.kmp.client.KmpTextResolver.Identity
