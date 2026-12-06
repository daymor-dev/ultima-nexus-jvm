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

@file:OptIn(ExperimentalWasmJsInterop::class)

package dev.daymor.ultimanexus.kmp.frontend

import kotlin.js.ExperimentalWasmJsInterop
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlinx.browser.window
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull

/**
 * A web browser's way to a provider sign-in: a popup, and a callback page that reports back over a `BroadcastChannel`.
 *
 * A popup rather than a redirect of the whole page, because a redirect unloads the application: the attempt would have
 * to be resumed from storage on the next load, and the PKCE verifier written somewhere a script could read it. The
 * popup keeps the attempt — verifier included — in memory.
 *
 * **Why a `BroadcastChannel` and not `window.opener`.** Providers' sign-in pages send `Cross-Origin-Opener-Policy`,
 * which severs the popup from its opener for good: once the popup has been to the provider, `window.opener` is `null`
 * even after it comes back to this origin. A channel needs only the two pages to share an origin. The same severing
 * makes `popup.closed` unreliable, so a popup the person closes is noticed only by the attempt running out of
 * [patience].
 *
 * The application serves the callback page at [callbackPath], beside itself, and the server registers
 * `<origin><callbackPath>` for this app's client. The page only has to post its address on the channel and close:
 * ```html
 * <!doctype html>
 * <script>
 *   new BroadcastChannel("federated-sign-in").postMessage(location.href);
 *   window.close();
 * </script>
 * ```
 *
 * `window.open` needs the transient activation of the click that started the attempt; a blocked popup is reported as a
 * failure the screen can show.
 *
 * ```kotlin
 * val browser = PopupAuthorizationBrowser()
 * ```
 *
 * @param callbackPath the path of the callback page, served beside the application.
 * @param channel the channel name the callback page posts on.
 * @param patience how long to wait for the callback page to report.
 */
public class PopupAuthorizationBrowser(
    private val callbackPath: String = DEFAULT_CALLBACK_PATH,
    private val channel: String = DEFAULT_CHANNEL,
    private val patience: Duration = 5.minutes,
) : AuthorizationBrowser {

    override suspend fun authorize(authorizeUrlFor: (redirectUri: String) -> String): BrowserReturn {
        val redirectUri = window.location.origin + callbackPath
        val received = CompletableDeferred<String>()
        val listening = listen(channel) { url -> received.complete(url) }

        try {
            if (!openPopup(authorizeUrlFor(redirectUri), POPUP_NAME, POPUP_FEATURES)) {
                return BrowserReturn.Failed("the browser blocked the sign-in window")
            }

            return withTimeoutOrNull(patience) { received.await() }?.let { BrowserReturn.Redirected(redirectUri, it) }
                ?: BrowserReturn.Dismissed
        } finally {
            close(listening)
        }
    }

    public companion object {

        /** The callback page's path unless another is chosen. */
        public const val DEFAULT_CALLBACK_PATH: String = "/oauth2-callback.html"

        /** The channel the callback page posts on unless another is chosen. */
        public const val DEFAULT_CHANNEL: String = "federated-sign-in"

        /** One named window, so a second attempt reuses the popup instead of stacking another. */
        private const val POPUP_NAME = "federated-sign-in"

        private const val POPUP_FEATURES = "popup,width=520,height=700"
    }
}

// Declared as JS functions because the DOM bindings for Kotlin/Wasm cover neither BroadcastChannel
// nor the boolean the popup check needs, and a Kotlin lambda crosses into JS directly as a function.
@JsFun(
    "(name, onMessage) => { const c = new BroadcastChannel(name); " +
        "c.onmessage = (e) => onMessage(String(e.data)); return c; }"
)
private external fun listen(name: String, onMessage: (String) -> Unit): JsAny

@JsFun("(channel) => channel.close()") private external fun close(channel: JsAny)

@JsFun("(url, name, features) => window.open(url, name, features) !== null")
private external fun openPopup(url: String, name: String, features: String): Boolean
