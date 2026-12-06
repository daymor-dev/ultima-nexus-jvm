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

package dev.daymor.ultimanexus.jvm.example.spring.frontend.multiplatform

import dev.daymor.ultimanexus.jvm.example.spring.frontend.multiplatform.i18n.TicketsWord
import dev.daymor.ultimanexus.jvm.example.spring.frontend.multiplatform.i18n.Translations
import dev.daymor.ultimanexus.kmp.frontend.UiText
import dev.daymor.ultimanexus.kmp.frontend.format
import dev.daymor.ultimanexus.kmp.frontend.plural
import dev.daymor.ultimanexus.kmp.frontend.resolve
import kotlin.test.Test
import kotlin.test.assertEquals

/** Proves the words generated from the server's message bundles reach the app, in each language, with no UI. */
class TicketTranslationsTest {

    private val french = Translations.catalogue.offered.first { it.tag == "fr" }
    private val japanese = Translations.catalogue.offered.first { it.tag == "ja" }

    @Test
    fun shouldOfferTheLanguagesOfTheBundlesWithTheDefaultFirst() {
        assertEquals(listOf("en", "fr", "ja"), Translations.catalogue.offered.map { it.tag })
        assertEquals("日本語", japanese.endonym)
    }

    @Test
    fun shouldReadAGeneratedWordInEachLanguage() {
        assertEquals("Tickets", Translations.catalogue.resolverFor(null).resolve(TicketsWord.TITLE.messageKey, "?"))
        assertEquals("チケット", Translations.catalogue.resolverFor(japanese).resolve(TicketsWord.TITLE.messageKey, "?"))
    }

    @Test
    fun shouldFillThePlaceholderOfAGeneratedWord() {
        assertEquals("Bon retour, Ana", Translations.catalogue.resolverFor(french).format(TicketsWord.WELCOME, "Ana"))
    }

    @Test
    fun shouldPickThePluralFormOfEachLanguage() {
        val english = Translations.catalogue.resolverFor(null)

        assertEquals("1 open ticket", english.plural(TicketsWord.OPEN, 1))
        assertEquals("3 open tickets", english.plural(TicketsWord.OPEN, 3))
        assertEquals("1 ticket ouvert", Translations.catalogue.resolverFor(french).plural(TicketsWord.OPEN, 1))
        assertEquals("未解決のチケット1件", Translations.catalogue.resolverFor(japanese).plural(TicketsWord.OPEN, 1))
    }

    // The catalogue is laid over the framework's own French and Japanese, so the generated screens' buttons switch too.
    @Test
    fun shouldTranslateTheFrameworksOwnWordsToo() {
        assertEquals("Enregistrer", Translations.catalogue.resolverFor(french).resolve(UiText.SAVE))
        assertEquals("保存", Translations.catalogue.resolverFor(japanese).resolve(UiText.SAVE))
    }
}
