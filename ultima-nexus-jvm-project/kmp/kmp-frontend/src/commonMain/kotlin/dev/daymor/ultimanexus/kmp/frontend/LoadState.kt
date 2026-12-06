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

package dev.daymor.ultimanexus.kmp.frontend

import dev.daymor.ultimanexus.kmp.client.KmpClientException
import dev.daymor.ultimanexus.kmp.client.KmpFailure
import dev.daymor.ultimanexus.kmp.client.KmpFailureKind
import dev.daymor.ultimanexus.kmp.client.KmpTextResolver
import dev.daymor.ultimanexus.kmp.client.resolve
import dev.daymor.ultimanexus.kmp.client.userMessage

/**
 * Where a screen's data currently stands: settled, in flight, or failed.
 *
 * Modelled as a sealed hierarchy rather than a pair of booleans so a renderer has to handle every case — an exhaustive
 * `when` over it cannot silently forget the failure branch, which is the one a hand-written screen is most likely to
 * drop.
 */
public sealed interface LoadState {

    /** Nothing is in flight; whatever the screen holds is what it should show. */
    public data object Idle : LoadState

    /** A load is in flight. */
    public data object Loading : LoadState

    /**
     * The last load failed.
     *
     * Carries a classified [KmpFailure] rather than a message, because a message is a string and a renderer that has
     * one will show it — which is how a parser error, a status line, or a server's internal detail ends up on a screen.
     * The developer's account of the same failure travels on the exception and belongs in a log.
     *
     * @property failure what went wrong, in terms a screen may render.
     */
    public data class Failed(val failure: KmpFailure) : LoadState {

        /**
         * The sentence a screen shows.
         *
         * @return the user-facing message.
         */
        public fun message(): String = failure.userMessage()

        /**
         * The sentence a screen shows, in the reader's language.
         *
         * @param text resolves the failure's key against the app's translations.
         * @return the translated message, or the built-in wording when untranslated.
         */
        public fun message(text: KmpTextResolver): String = text.resolve(failure)

        public companion object {

            /**
             * A failure of unknown cause.
             *
             * For a screen that has no classified failure to hand — a state holder catching something the transport did
             * not raise.
             *
             * @return the failed state.
             */
            public fun unknown(): Failed = Failed(KmpFailure(KmpFailureKind.UNKNOWN))
        }
    }
}

/**
 * The failed state this rejected call should put a screen into.
 *
 * The one conversion from a caught exception to a rendered state, so a state holder never has to decide what to show —
 * and cannot decide to show the exception's own message, which is the developer's.
 *
 * @return the failed state carrying this call's classified failure.
 */
public fun KmpClientException.toLoadState(): LoadState.Failed = LoadState.Failed(failure)
