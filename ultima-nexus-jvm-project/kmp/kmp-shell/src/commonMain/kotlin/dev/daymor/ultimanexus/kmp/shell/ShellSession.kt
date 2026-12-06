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

package dev.daymor.ultimanexus.kmp.shell

import dev.daymor.ultimanexus.kmp.account.AccountClient
import dev.daymor.ultimanexus.kmp.account.AccountSession
import dev.daymor.ultimanexus.kmp.account.LoginKeeper
import dev.daymor.ultimanexus.kmp.account.SessionEndedListener
import dev.daymor.ultimanexus.kmp.client.InMemoryTokenStore
import dev.daymor.ultimanexus.kmp.client.KmpTokenStore
import dev.daymor.ultimanexus.kmp.client.KtorClientTransport
import dev.daymor.ultimanexus.kmp.client.kmpHttpClient
import io.ktor.client.engine.HttpClientEngine

/**
 * Builds the account session an entry point shares with the rest of the app.
 *
 * The session needs the account routes twice, on a transport with no credentials for the routes that issue tokens and
 * on one carrying the session's credentials for the rest, and the two must not be the same client. This wires both over
 * one engine factory, so every entry point gets that right the same way.
 *
 * ```kotlin
 * val session = shellSession(engine = { OkHttp.create() }, apiUrl = "http://localhost:8080/api", listener = hook)
 *
 * // a browser: the password manager saves what a person signed in with
 * val web = shellSession(engine = { Js.create() }, apiUrl = "/api", cookieSession = true, logins = BrowserPasswordManager())
 * ```
 *
 * @param engine makes an engine; called twice, once for each transport.
 * @param apiUrl where the backend is reachable, including the API prefix.
 * @param store where the tokens are kept; in memory by default, which forgets them when the process ends.
 * @param listener told once when the session ends.
 * @param basePath where the server mounts the account module.
 * @param cookieSession `true` on a browser, where the refresh token lives in an `HttpOnly` cookie.
 * @param acceptLanguage the language of the mails the server sends, an `Accept-Language` value read on every request,
 *   or `null` for the server's default; pass the language the person chose in the app.
 * @param logins offered every login the server accepted (sign-in, registration, reset, password change), so the
 *   platform's password manager can save it; pass the frontend's `PasswordManager` of the platform, `null` offers
 *   nothing.
 * @return the session, not yet restored.
 */
public fun shellSession(
    engine: () -> HttpClientEngine,
    apiUrl: String,
    store: KmpTokenStore = InMemoryTokenStore(),
    listener: SessionEndedListener? = null,
    basePath: String = AccountClient.DEFAULT_BASE_PATH,
    cookieSession: Boolean = false,
    acceptLanguage: () -> String? = { null },
    logins: LoginKeeper? = null,
): AccountSession {
    val urls = mapOf(AccountClient.DEFAULT_SERVICE to apiUrl)

    return AccountSession(
        anonymous =
            AccountClient(
                KtorClientTransport(kmpHttpClient(engine()), urls),
                basePath = basePath,
                acceptLanguage = acceptLanguage,
            ),
        authenticated = { credentials ->
            AccountClient(
                KtorClientTransport(kmpHttpClient(engine(), credentials = credentials), urls),
                basePath = basePath,
                acceptLanguage = acceptLanguage,
            )
        },
        store = store,
        listener = listener,
        cookieSession = cookieSession,
        logins = logins,
    )
}
