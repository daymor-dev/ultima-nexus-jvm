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
 * One translatable word: the key a translation is looked up under and the text shown when nothing is translated.
 *
 * Implemented by [UiText] and by every enumeration the translation generator emits from an application's
 * `messages.properties`, so one accessor, [uiText], reads all of them.
 *
 * ```kotlin
 * Text(uiText(LibraryWord.TITLE))
 * ```
 *
 * @author Malcolm Rozé
 * @since 0.9.0
 */
public interface UiWord {

    /** The word shown when nothing is translated: the default language's text (for a plural word, its `other` form). */
    public val text: String

    /**
     * The bundle key a translation is looked up under.
     *
     * A plural word's forms are `<key>.one`, `<key>.other` and so on; the key itself names the family.
     */
    public val messageKey: String
}
