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

import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.browser.auth.AuthTabIntent
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Android's way to a provider sign-in: an Auth Tab, falling back to a Custom Tab.
 *
 * The Auth Tab (AndroidX Browser 1.9, Chrome 137 and later) is the browser surface recommended for this: the person
 * signs in in their own browser, with its saved passwords and passkeys, in a tab the app cannot read, and the redirect
 * comes back as an activity result — no intent filter involved. Where the browser has no Auth Tab, `AuthTabIntent`
 * opens a plain Custom Tab instead, and the redirect then arrives the older way, as an intent: the Activity that
 * receives it hands it to [onRedirect]. Both paths end in the same place, and the first answer wins.
 *
 * The redirect URI is either a claimed `https` link — an App Link, whose ownership the system verifies, and the better
 * choice — or a private-use scheme in reverse-domain form (`com.example.notes:/callback`). The server must register the
 * same URI for this app's client.
 *
 * For the Custom Tab fallback, the Activity receiving the redirect declares an intent filter for it:
 * ```xml
 * <activity android:name=".SignInRedirectActivity" android:exported="true" android:launchMode="singleTask">
 *     <intent-filter>
 *         <action android:name="android.intent.action.VIEW" />
 *         <category android:name="android.intent.category.DEFAULT" />
 *         <category android:name="android.intent.category.BROWSABLE" />
 *         <data android:scheme="com.example.notes" android:path="/callback" />
 *     </intent-filter>
 * </activity>
 * ```
 *
 * Keep one instance for the process, like the session it serves, and [attach] it in every Activity's `onCreate`:
 * ```kotlin
 * val browser = AuthTabAuthorizationBrowser("com.example.notes:/callback")
 * // in MainActivity.onCreate, before the Activity is started:
 * browser.attach(this)
 * // in SignInRedirectActivity.onCreate:
 * intent?.data?.let(browser::onRedirect)
 * ```
 *
 * @param redirectUri the redirect URI the server sends the result to.
 */
public class AuthTabAuthorizationBrowser(private val redirectUri: String) : AuthorizationBrowser {

    private val redirect: Uri = Uri.parse(redirectUri)

    /** The launcher of the Activity currently shown, or `null` between Activities. */
    private var launcher: ActivityResultLauncher<Intent>? = null

    /** The attempt waiting for the browser, if any. */
    private var pending: CompletableDeferred<BrowserReturn>? = null

    // On the main thread throughout: a launcher may only be launched from it and the results arrive
    // on it, so the waiting attempt is only ever touched from one thread.
    override suspend fun authorize(authorizeUrlFor: (redirectUri: String) -> String): BrowserReturn =
        withContext(Dispatchers.Main) {
            val registered =
                launcher ?: return@withContext BrowserReturn.Failed("no activity is shown to open the sign-in from")
            val awaiting = CompletableDeferred<BrowserReturn>()

            pending?.complete(BrowserReturn.Dismissed)
            pending = awaiting

            try {
                launch(registered, Uri.parse(authorizeUrlFor(redirectUri)))
                awaiting.await()
            } finally {
                if (pending === awaiting) {
                    pending = null
                }
            }
        }

    /**
     * Registers the result launcher against a new Activity.
     *
     * Must be called before the Activity is started — in `onCreate` — because a launcher cannot be registered once it
     * is.
     *
     * @param activity the Activity the sign-in is opened from.
     */
    public fun attach(activity: ComponentActivity) {
        val registered = AuthTabIntent.registerActivityResultLauncher(activity) { result -> onAuthResult(result) }

        launcher = registered
        // Dropped with its Activity: the launcher holds that Activity's registry, and keeping it past
        // onDestroy would keep the whole Activity alive until the next one attaches.
        activity.lifecycle.addObserver(
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_DESTROY && launcher === registered) {
                    launcher = null
                }
            }
        )
    }

    /**
     * Receives a redirect that arrived as an intent — the Custom Tab fallback.
     *
     * @param uri the address the browser was sent to.
     * @return whether it was this sign-in's redirect.
     */
    public fun onRedirect(uri: Uri): Boolean {
        if (uri.scheme != redirect.scheme || uri.authority != redirect.authority || uri.path != redirect.path) {
            return false
        }
        finish(BrowserReturn.Redirected(redirectUri, uri.toString()))

        return true
    }

    private fun launch(registered: ActivityResultLauncher<Intent>, address: Uri) {
        val tab = AuthTabIntent.Builder().build()

        if (redirect.scheme == HTTPS) {
            tab.launch(registered, address, redirect.host.orEmpty(), redirect.path.orEmpty())
        } else {
            tab.launch(registered, address, redirect.scheme.orEmpty())
        }
    }

    private fun onAuthResult(result: AuthTabIntent.AuthResult) {
        val returned = result.resultUri

        finish(
            when {
                result.resultCode == AuthTabIntent.RESULT_OK && returned != null ->
                    BrowserReturn.Redirected(redirectUri, returned.toString())

                result.resultCode == AuthTabIntent.RESULT_CANCELED -> BrowserReturn.Dismissed
                else -> BrowserReturn.Failed("the sign-in tab ended with result ${result.resultCode}")
            }
        )
    }

    private fun finish(returned: BrowserReturn) {
        pending?.complete(returned)
        pending = null
    }

    private companion object {

        const val HTTPS = "https"
    }
}
