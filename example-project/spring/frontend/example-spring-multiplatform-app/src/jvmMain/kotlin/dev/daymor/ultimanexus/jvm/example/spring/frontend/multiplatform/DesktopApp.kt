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

import androidx.compose.runtime.remember
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import dev.daymor.ultimanexus.jvm.example.spring.frontend.multiplatform.frontend.compose.AppServices
import dev.daymor.ultimanexus.jvm.example.spring.frontend.multiplatform.frontend.compose.TicketsApp
import dev.daymor.ultimanexus.kmp.client.KtorClientTransport
import dev.daymor.ultimanexus.kmp.client.kmpHttpClient
import dev.daymor.ultimanexus.kmp.frontend.DesktopFilePicker
import dev.daymor.ultimanexus.kmp.frontend.FilePreferenceStore
import dev.daymor.ultimanexus.kmp.frontend.SkiaImageCodec
import dev.daymor.ultimanexus.kmp.frontend.desktopLanguage
import dev.daymor.ultimanexus.kmp.store.platform.platformOfflineStores
import io.ktor.client.engine.okhttp.OkHttp
import kotlinx.coroutines.MainScope

/**
 * Hosts the shared screens in a desktop window.
 *
 * Written once by the shell generator and yours from then on. A desktop application reaches the backend on localhost,
 * unlike the Android emulator, which addresses the host machine as 10.0.2.2.
 */
public fun main() {

    val scope = MainScope()
    val transport =
        KtorClientTransport(httpClient = kmpHttpClient(OkHttp.create()), baseUrls = AppServices.baseUrls(API_URL))
    val stores = platformOfflineStores(AppServices.STORE_NAME)
    val preferences = FilePreferenceStore()

    application {
        Window(onCloseRequest = ::exitApplication, title = "Tickets") {
            TicketsApp(
                transport = transport,
                scope = scope,
                stores = stores,
                preferences = preferences,
                imageCodec = SkiaImageCodec,
                platformLanguage = desktopLanguage(),
                picker = remember { DesktopFilePicker() },
            )
        }
    }
}

private const val API_URL = "http://localhost:8080/api"
