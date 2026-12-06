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

/**
 * A language the application is offered in.
 *
 * A value class over the app's own list rather than an enumeration, because the set of languages belongs to the
 * application and not to the framework: one app ships English and Japanese, the next ships eleven, and neither can be a
 * fixed constant here.
 *
 * Each carries its **endonym** — its name in its own language and script, never translated into whatever the interface
 * currently shows. The reason is decisive rather than stylistic: the person who needs the language menu is by
 * definition the one who cannot read the current language, so offering them "Japanese" written in English is useless,
 * while 日本語 is legible to them whatever the interface is set to. It is also the only labelling that stays correct as
 * the interface language changes.
 *
 * There are deliberately no flags. A flag is a country and a language is not: Spanish is spoken across twenty
 * countries, Switzerland has four national languages, and picking a flag for a language tells a large share of its
 * speakers that their variant is the secondary one.
 *
 * ```kotlin
 * val languages = listOf(UiLanguage("en", "English"), UiLanguage("ja", "日本語"))
 * ```
 *
 * @property tag the BCP 47 tag, used to pick the bundle and set the document language.
 * @property endonym the language's name in its own language.
 * @see LanguageState
 * @author Malcolm Rozé
 * @since 0.9.0
 */
public data class UiLanguage(public val tag: String, public val endonym: String) {

    public companion object {

        /**
         * The offered language matching a platform locale.
         *
         * Matches on the primary subtag only, so `fr-CA` and `fr-FR` both resolve to the offered French — a regional
         * variant the app does not distinguish should not fall back past it to the first language in the list.
         *
         * @param offered the languages the application ships, in the order they are shown.
         * @param tag the platform's locale tag, in any case and with any region.
         * @return the language to use, or the first offered when none matches.
         */
        public fun of(offered: List<UiLanguage>, tag: String?): UiLanguage? {
            if (offered.isEmpty()) {
                return null
            }
            val primary = tag?.substringBefore('-')?.substringBefore('_')?.lowercase()

            return offered.firstOrNull { it.tag.lowercase() == primary } ?: offered.first()
        }
    }
}
