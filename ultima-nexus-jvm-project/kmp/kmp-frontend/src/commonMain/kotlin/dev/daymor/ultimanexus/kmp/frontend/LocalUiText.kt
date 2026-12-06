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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import dev.daymor.ultimanexus.kmp.client.KmpTextResolver

/**
 * The resolver the generated screens translate through.
 *
 * A `CompositionLocal` rather than a parameter on every screen, because the language is READ by almost every composable
 * and CHANGED by exactly one — which is the shape this mechanism exists for. Threading a resolver through each
 * generated screen's signature would put it in the one place a consumer cannot edit, and a screen that took one would
 * be unusable without it.
 *
 * It defaults to {@link KmpTextResolver#Identity}, so an application that ships no translations renders the built-in
 * English rather than failing — and a generated screen in a preview or a test still draws words without any setup.
 *
 * <p>
 * An application makes its own translations apply by providing a resolver once, around its content: </p>
 *
 * ```kotlin
 * CompositionLocalProvider(LocalUiText provides myResolver) {
 *
 *     AppTheme { MyNavHost() }
 * }
 * ```
 *
 * @see UiText
 * @author Malcolm Rozé
 * @since 0.9.0
 */
public val LocalUiText: ProvidableCompositionLocal<KmpTextResolver> = compositionLocalOf { KmpTextResolver.Identity }

/**
 * The translated word for a catalogue entry, taken from the resolver in scope.
 *
 * The accessor the generated screens call. It cannot be handed a key and a fallback that disagree, because it takes
 * both from the constant.
 *
 * ```kotlin
 * Text(text = uiText(UiText.SAVE))
 * ```
 *
 * @param text the word wanted.
 * @return its translation, or the framework's own English when the resolver has none.
 */
@Composable public fun uiText(text: UiWord): String = LocalUiText.current.resolve(text.messageKey, text.text)

/**
 * The translated word with its placeholders filled, taken from the resolver in scope.
 *
 * ```kotlin
 * Text(text = uiText(UiText.FILTERS_ACTIVE, 3))
 * ```
 *
 * @param text the word wanted.
 * @param args the values for `{0}`, `{1}`, ... (see [MessageTemplate]).
 * @return the translation, or the default text, formatted.
 */
@Composable public fun uiText(text: UiWord, vararg args: Any?): String = LocalUiText.current.format(text, *args)

/**
 * The plural form of a word that fits a count, taken from the resolver in scope.
 *
 * @param text the plural word wanted.
 * @param count how many; it is `{0}` in the message.
 * @param args further values for `{1}`, `{2}`, ...
 * @return the form that fits the count in the language in scope, formatted.
 */
@Composable
public fun uiPlural(text: UiWord, count: Long, vararg args: Any?): String =
    LocalUiText.current.plural(text, count, *args)

/**
 * Provides the translations of a language to everything inside, and changes them when the language changes.
 *
 * The one place an application wires its catalogue in. Because the resolver is derived from [language] and provided
 * through [LocalUiText], choosing another language recomposes every screen that reads a word, without a restart.
 *
 * ```kotlin
 * ProvideUiText(Translations.catalogue, languageState.language.collectAsState().value) { AppContent() }
 * ```
 *
 * @param catalogue the translations the application ships.
 * @param language the language to draw in; `null` draws the catalogue's default.
 * @param content what is drawn in that language.
 */
@Composable
public fun ProvideUiText(catalogue: UiCatalogue, language: UiLanguage?, content: @Composable () -> Unit) {
    val strings = remember(catalogue, language) { catalogue.resolverFor(language) }

    CompositionLocalProvider(LocalUiText provides strings, content = content)
}

/**
 * Provides the translations of the language a [LanguageState] currently holds.
 *
 * @param catalogue the translations the application ships.
 * @param languages the state the language is read from.
 * @param content what is drawn in that language.
 */
@Composable
public fun ProvideUiText(catalogue: UiCatalogue, languages: LanguageState, content: @Composable () -> Unit) {
    val language by languages.language.collectAsState()

    ProvideUiText(catalogue, language, content)
}

/**
 * The translated word for an entity or field key, taken from the resolver in scope.
 *
 * The overload the generated screens call for the names the application itself declares — an entity's title and each
 * field's label — which have no constant to take a key from. The generator derives the key the same way the
 * server-rendered frontends do, so one bundle entry names a field on every surface it appears on.
 *
 * ```kotlin
 * Text(text = uiText("ultima-nexus.field.track.title", "Title"))
 * ```
 *
 * @param key the bundle key the translation is looked up under.
 * @param fallback the English shown when the resolver has none.
 * @return the translation, or the fallback.
 */
@Composable public fun uiText(key: String, fallback: String): String = LocalUiText.current.resolve(key, fallback)
