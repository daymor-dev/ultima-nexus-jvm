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

/**
 * Takes the person to a sign-in page in the system's browser and brings back where it sent them.
 *
 * The platform half of a provider sign-in, and the only half: building the address, checking what came back and
 * redeeming the code are the same everywhere and live in [BrokerFederatedSignIn]. What differs is the browser surface
 * and how its redirect reaches the app — an Auth Tab on Android, `ASWebAuthenticationSession` on iOS, the system
 * browser and a loopback listener on a desktop, a popup and a callback page in a web browser. The framework ships one
 * implementation per platform it builds for: `AuthTabAuthorizationBrowser` (Android), `WebAuthenticationSessionBrowser`
 * (iOS), `LoopbackAuthorizationBrowser` (desktop JVM) and `PopupAuthorizationBrowser` (browser).
 *
 * An interface rather than an `expect` declaration, for the reason [FederatedSignIn] is one: the target set is chosen
 * by the consumer's build, and an `expect` would fail the build of a target that merely has no browser — or whose
 * application prefers an AppAuth-style library, which is a perfectly good implementation of this.
 *
 * The platform chooses its redirect URI, which is why [authorize] asks for the address rather than taking it: a desktop
 * listens on a port the operating system picks, so its URI exists only once the listener does.
 *
 * ```kotlin
 * val browser = AuthorizationBrowser { authorizeUrlFor ->
 *     val redirectUri = "com.example.notes:/callback"
 *     when (val result = appAuth.open(authorizeUrlFor(redirectUri))) {
 *         null -> BrowserReturn.Dismissed
 *         else -> BrowserReturn.Redirected(redirectUri, result)
 *     }
 * }
 * ```
 */
public fun interface AuthorizationBrowser {

    /**
     * Opens the page [authorizeUrlFor] builds for this platform's redirect URI, and suspends until the browser is sent
     * to that URI or the person gives up.
     *
     * @param authorizeUrlFor builds the page's address from the redirect URI the platform listens on.
     * @return what came back.
     */
    public suspend fun authorize(authorizeUrlFor: (redirectUri: String) -> String): BrowserReturn
}

/**
 * What a sign-in page came back with.
 *
 * ```kotlin
 * when (returned) {
 *     is BrowserReturn.Redirected -> redeem(returned.url)
 *     BrowserReturn.Dismissed -> Unit
 *     is BrowserReturn.Failed -> log(returned.reason)
 * }
 * ```
 */
public sealed interface BrowserReturn {

    /**
     * The browser was sent to the platform's redirect URI.
     *
     * @property redirectUri the redirect URI the attempt was started with, which the redemption repeats.
     * @property url the full address it was sent to, carrying the result in its query.
     */
    public data class Redirected(val redirectUri: String, val url: String) : BrowserReturn

    /** The person closed the page, or went back, without finishing. */
    public data object Dismissed : BrowserReturn

    /**
     * The page could not be shown or its result could not be received.
     *
     * @property reason what went wrong, for a log rather than for a screen.
     */
    public data class Failed(val reason: String) : BrowserReturn
}
