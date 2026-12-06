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

import kotlin.coroutines.resume
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import platform.AuthenticationServices.ASPresentationAnchor
import platform.AuthenticationServices.ASWebAuthenticationPresentationContextProvidingProtocol
import platform.AuthenticationServices.ASWebAuthenticationSession
import platform.AuthenticationServices.ASWebAuthenticationSessionErrorCodeCanceledLogin
import platform.AuthenticationServices.ASWebAuthenticationSessionErrorDomain
import platform.Foundation.NSURL
import platform.UIKit.UIApplication
import platform.UIKit.UISceneActivationStateForegroundActive
import platform.UIKit.UIWindow
import platform.UIKit.UIWindowScene
import platform.darwin.NSObject

/**
 * iOS's way to a provider sign-in: `ASWebAuthenticationSession`.
 *
 * The system's own surface for exactly this, and the one RFC 8252 names for iOS. It shares the Safari session — saved
 * passwords, passkeys, an existing provider sign-in — shows the person which app is asking, and returns the redirect
 * straight to this call, so no URL-scheme handler has to be registered. Dismissing the sheet is reported as a
 * dismissal, never as a failure.
 *
 * The redirect uses a private-use scheme in reverse-domain form (`com.example.notes:/callback`), which the server must
 * register for this app's client. Not ephemeral: an ephemeral session would make the person sign in to the provider
 * again every time, the opposite of what signing in with a provider is for.
 *
 * ```kotlin
 * val browser = WebAuthenticationSessionBrowser(callbackScheme = "com.example.notes",
 *     redirectUri = "com.example.notes:/callback")
 * ```
 *
 * @param callbackScheme the scheme the session watches for, the scheme of [redirectUri].
 * @param redirectUri the redirect URI the server sends the result to.
 */
public class WebAuthenticationSessionBrowser(private val callbackScheme: String, private val redirectUri: String) :
    AuthorizationBrowser {

    /** Keeps the provider alive: the session holds its presentation-context provider weakly. */
    private val anchor = KeyWindowAnchor()

    // ASWebAuthenticationSession is reached through cinterop, which Kotlin/Native marks experimental.
    @OptIn(ExperimentalForeignApi::class)
    override suspend fun authorize(authorizeUrlFor: (redirectUri: String) -> String): BrowserReturn =
        withContext(Dispatchers.Main) {
            val url =
                NSURL.URLWithString(authorizeUrlFor(redirectUri))
                    ?: return@withContext BrowserReturn.Failed("the sign-in address is not a valid URL")

            suspendCancellableCoroutine<BrowserReturn> { continuation ->
                val session =
                    ASWebAuthenticationSession(url, callbackScheme) { callback, error ->
                        val returned = callback?.absoluteString
                        val outcome: BrowserReturn =
                            when {
                                returned != null -> BrowserReturn.Redirected(redirectUri, returned)
                                error != null &&
                                    error.domain == ASWebAuthenticationSessionErrorDomain &&
                                    error.code == ASWebAuthenticationSessionErrorCodeCanceledLogin ->
                                    BrowserReturn.Dismissed

                                else ->
                                    BrowserReturn.Failed(
                                        error?.localizedDescription ?: "the sign-in ended without a result"
                                    )
                            }

                        if (continuation.isActive) {
                            continuation.resume(outcome)
                        }
                    }

                session.presentationContextProvider = anchor
                session.prefersEphemeralWebBrowserSession = false
                continuation.invokeOnCancellation { session.cancel() }

                if (!session.start()) {
                    continuation.resume(BrowserReturn.Failed("the sign-in sheet could not be shown"))
                }
            }
        }
}

/** Presents the sign-in sheet over the window the person is looking at. */
private class KeyWindowAnchor : NSObject(), ASWebAuthenticationPresentationContextProvidingProtocol {

    override fun presentationAnchorForWebAuthenticationSession(
        session: ASWebAuthenticationSession
    ): ASPresentationAnchor =
        UIApplication.sharedApplication.connectedScenes
            .filterIsInstance<UIWindowScene>()
            .filter { it.activationState == UISceneActivationStateForegroundActive }
            .flatMap { scene -> scene.windows.filterIsInstance<UIWindow>() }
            .firstOrNull { it.isKeyWindow() } ?: UIWindow()
}
