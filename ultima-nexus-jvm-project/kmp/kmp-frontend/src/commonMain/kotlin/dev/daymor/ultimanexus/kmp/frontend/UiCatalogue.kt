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

import dev.daymor.ultimanexus.kmp.client.KmpTextResolver

/**
 * Every translation an application ships, held as data.
 *
 * Plain maps in code rather than platform resource bundles: a Kotlin Multiplatform app has no one resource mechanism
 * that reaches every target and can change language while it runs, and a lookup in a map needs no reflection, so it
 * behaves the same in an Android release build, in the browser and on the desktop. The translation generator writes the
 * maps from the application's `messages_<language>.properties`, so the bundles stay the one source of truth.
 *
 * A language the catalogue does not hold, or a key a language does not hold, falls back to the default language's
 * table, then to the English the caller passed in. That chain is what lets a half-translated language read correctly.
 *
 * ```kotlin
 * val strings = Translations.catalogue.resolverFor(language)
 * strings.resolve("sample.library.title", "Library")
 * ```
 *
 * @property default the language the words are written in; the last table consulted.
 * @property offered the languages the catalogue holds, the default first.
 * @author Malcolm Rozé
 * @since 0.9.0
 */
public class UiCatalogue(public val default: UiLanguage, tables: Map<UiLanguage, Map<String, String>>) {

    private val byTag: Map<String, Map<String, String>> =
        tables.entries.associate { it.key.tag.lowercase() to it.value }

    /** The languages held, the default first and the rest in the order given. */
    public val offered: List<UiLanguage> = listOf(default) + tables.keys.filter { it != default }

    /**
     * The resolver for a language.
     *
     * @param language the language wanted; `null` or an unknown one answers the default language.
     * @return a resolver that follows the fallback chain.
     */
    public fun resolverFor(language: UiLanguage?): UiStrings {
        val tag = (language ?: default).tag.lowercase()
        val chain =
            listOfNotNull(
                    byTag[tag],
                    byTag[tag.substringBefore('-').substringBefore('_')],
                    byTag[default.tag.lowercase()],
                )
                .distinct()

        return UiStrings(language?.tag ?: default.tag, chain)
    }

    /**
     * This catalogue with another one underneath it.
     *
     * Used to put the framework's own words ([FrameworkTranslations]) under the application's: for each language this
     * catalogue holds, the other's table for the same language is the base and this one's entries win. A language only
     * the other holds is not added, because a language is offered by the application, not by a library.
     *
     * @param base the catalogue whose entries this one overrides.
     * @return the combined catalogue, with this catalogue's default language and languages.
     */
    public fun over(base: UiCatalogue): UiCatalogue =
        UiCatalogue(
            default,
            offered.associateWith { language ->
                (base.byTag[language.tag.lowercase()] ?: emptyMap()) + (byTag[language.tag.lowercase()] ?: emptyMap())
            },
        )

    /**
     * Every key a language holds.
     *
     * @param language the language to look at.
     * @return its keys, empty for a language the catalogue does not hold.
     */
    public fun keysOf(language: UiLanguage): Set<String> = byTag[language.tag.lowercase()]?.keys ?: emptySet()
}

/**
 * A [KmpTextResolver] over one language of a [UiCatalogue].
 *
 * It is a plain value: switching language is providing another one, which recomposes everything that reads it, with no
 * restart. See [ProvideUiText].
 *
 * @property tag the BCP 47 tag the plural rules are chosen by.
 * @author Malcolm Rozé
 * @since 0.9.0
 */
public class UiStrings internal constructor(public val tag: String, private val chain: List<Map<String, String>>) :
    KmpTextResolver {

    override fun resolve(key: String, fallback: String): String {
        for (table in chain) {
            val found = table[key]

            if (found != null) {
                return found
            }
        }

        return fallback
    }
}

private const val ABSENT = "\u0000absent"

/**
 * The word with its placeholders filled.
 *
 * @param word the word wanted.
 * @param args the values for `{0}`, `{1}`, ... (see [MessageTemplate]).
 * @return the translation, or the default text, formatted.
 */
public fun KmpTextResolver.format(word: UiWord, vararg args: Any?): String =
    MessageTemplate.format(resolve(word.messageKey, word.text), *args)

/**
 * The plural form of a word that fits a count, with its placeholders filled.
 *
 * The family is the keys `<key>.one`, `<key>.other` and so on. The form is chosen by the resolver's language
 * ([UiStrings.tag]; English for any other resolver), then falls back to `other`, then to the word's own text. The count
 * is `{0}`; further arguments follow as `{1}`, ...
 *
 * ```kotlin
 * strings.plural(HistoryWord.PLAYS_COUNT, 3) // "3 plays" in English, "3 lectures" in French
 * ```
 *
 * @param word the plural word wanted.
 * @param count how many.
 * @param args further values for `{1}`, `{2}`, ...
 * @return the form that fits, formatted.
 */
public fun KmpTextResolver.plural(word: UiWord, count: Long, vararg args: Any?): String {
    val tag = (this as? UiStrings)?.tag ?: "en"
    val category = PluralRules.categoryOf(tag, count)
    val form =
        resolve("${word.messageKey}.$category", ABSENT).takeUnless { it == ABSENT }
            ?: resolve("${word.messageKey}.${PluralRules.OTHER}", word.text)

    return MessageTemplate.format(form, count, *args)
}
