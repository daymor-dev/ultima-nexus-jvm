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

package dev.daymor.ultimanexus.jvm.application.contract.ui;

import java.io.Serializable;

/**
 * Turns a message key into the sentence a person reads, in their language.
 *
 * <p>
 * The seam that keeps localisation out of the neutral model. Each renderer has
 * its own translation mechanism — Spring's {@code MessageSource} behind
 * Thymeleaf, Vaadin's {@code I18NProvider}, a Compose resource bundle — and none
 * of them may appear in a contract type. So the contract states the one thing
 * they have in common, a key resolved against a locale, and every renderer
 * supplies it over its own machinery.
 * </p>
 *
 * <p>
 * Every method takes a fallback rather than throwing or returning
 * {@code null} on a missing key. A missing translation is the normal state of a
 * half-translated application, and the correct behaviour is to show the default
 * sentence — never a blank space, and never a key. That is what makes
 * {@link UiFailure#message()} the floor under the whole mechanism: the
 * guarantee of a user-friendly message does not depend on any bundle existing.
 * </p>
 *
 * {@snippet :
 *
 * final UiTextResolver resolver = UiTextResolver.identity();
 *
 * final String shown = resolver.resolve(UiFailure.CONFLICT);
 * }
 *
 * @author Malcolm Rozé
 * @see    UiFailure
 * @since  0.9.0
 */
public interface UiTextResolver extends Serializable {

    /**
     * A resolver that translates nothing and returns every fallback as-is.
     *
     * <p>
     * The default an application gets when it has declared no languages, and
     * the reason localisation is additive: the rendered result is identical to
     * what the same code produced before a resolver existed.
     * </p>
     *
     * @return a resolver that always answers with the fallback.
     */
    static UiTextResolver identity() {

        return (key, fallback) -> fallback;
    }

    /**
     * The translation for a key, or {@code fallback} when there is none.
     *
     * @param  key      the bundle key, such as
     *                  {@code ultima-nexus.failure.conflict}.
     * @param  fallback the sentence to show when the key resolves to nothing.
     * @return          the text to render, never {@code null}.
     */
    String resolve(String key, String fallback);

    /**
     * The translated word for one of the framework's own words.
     *
     * <p>
     * The overload callers should reach for, because it cannot be called with a
     * key and a fallback that disagree — it takes both from the constant.
     * </p>
     *
     * @param  word the word to show.
     * @return      the translation, or the framework's own English when
     *              untranslated.
     */
    default String resolve(final UiWord word) {

        return resolve(word.messageKey(), word.text());
    }

    /**
     * The translated sentence for a failure.
     *
     * <p>
     * The overload callers should reach for, because it cannot be called with a
     * key and a fallback that disagree — it takes both from the failure itself.
     * </p>
     *
     * @param  failure what went wrong.
     * @return         the sentence to show, translated when a translation
     *                 exists and the enum's own wording otherwise.
     */
    default String resolve(final UiFailure failure) {

        return resolve(failure.messageKey(), failure.message());
    }
}
