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

package dev.daymor.ultimanexus.jvm.example.spring.frontend.multiplatform

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import dev.daymor.ultimanexus.jvm.example.spring.frontend.multiplatform.frontend.compose.AppServices
import dev.daymor.ultimanexus.jvm.example.spring.frontend.multiplatform.frontend.compose.TicketsApp
import dev.daymor.ultimanexus.kmp.client.KtorClientTransport
import dev.daymor.ultimanexus.kmp.client.kmpHttpClient
import dev.daymor.ultimanexus.kmp.frontend.BrowserFilePicker
import dev.daymor.ultimanexus.kmp.frontend.BrowserPasswordManager
import dev.daymor.ultimanexus.kmp.frontend.BrowserPreferenceStore
import dev.daymor.ultimanexus.kmp.frontend.LocalPasswordManager
import dev.daymor.ultimanexus.kmp.frontend.SkiaImageCodec
import dev.daymor.ultimanexus.kmp.frontend.bindToBrowserHistory
import dev.daymor.ultimanexus.kmp.frontend.browserLanguage
import dev.daymor.ultimanexus.kmp.store.platform.platformOfflineStores
import io.ktor.client.engine.js.Js
import kotlinx.coroutines.MainScope

/**
 * Hosts the shared screens in a browser.
 *
 * Written once by the shell generator and yours from then on. The base URL is a same-origin path, because a browser
 * refuses a cross-origin request the backend has not allowed. The container id has to match the one in the page that
 * loads the bundle: a mismatch renders an empty page rather than failing.
 */
@OptIn(ExperimentalComposeUiApi::class)
public fun main() {

    val scope = MainScope()
    val transport =
        KtorClientTransport(httpClient = kmpHttpClient(Js.create()), baseUrls = AppServices.baseUrls(API_URL))
    val stores = platformOfflineStores(AppServices.STORE_NAME)
    val preferences = BrowserPreferenceStore()

    // A browser sees nothing of a canvas: the manager puts a real form beside it for the credential fields, so Chrome,
    // Safari and Firefox can offer to save and fill the sign-in. Build the account session with the same instance
    // (`shellSession(..., logins = passwords)`) so an accepted login is also stored through the Credential Management
    // API.
    val passwords = BrowserPasswordManager()

    ComposeViewport(viewportContainerId = "composeApp") {
        CompositionLocalProvider(LocalPasswordManager provides passwords) {
            TicketsApp(
                transport = transport,
                scope = scope,
                stores = stores,
                preferences = preferences,
                imageCodec = SkiaImageCodec,
                platformLanguage = browserLanguage(),
                picker = BrowserFilePicker(),
                onNavHostReady = { navController -> navController.bindToBrowserHistory() },
            )
        }
    }
}

private const val API_URL = "/api"
