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
import androidx.compose.ui.window.ComposeUIViewController
import dev.daymor.ultimanexus.jvm.example.spring.frontend.multiplatform.frontend.compose.AppServices
import dev.daymor.ultimanexus.jvm.example.spring.frontend.multiplatform.frontend.compose.TicketsApp
import dev.daymor.ultimanexus.kmp.client.KtorClientTransport
import dev.daymor.ultimanexus.kmp.client.kmpHttpClient
import dev.daymor.ultimanexus.kmp.frontend.IosPasswordManager
import dev.daymor.ultimanexus.kmp.frontend.LocalPasswordManager
import dev.daymor.ultimanexus.kmp.frontend.SkiaImageCodec
import dev.daymor.ultimanexus.kmp.store.platform.platformOfflineStores
import io.ktor.client.engine.darwin.Darwin
import kotlinx.coroutines.CoroutineScope
import platform.UIKit.UIViewController

/**
 * Hosts the shared screens on iOS.
 *
 * Written once by the shell generator and yours from then on. Returns a plain `UIViewController`, so a SwiftUI or UIKit
 * application embeds the screens like any other view controller. The scope is a parameter because its lifetime belongs
 * to whoever presents the controller.
 *
 * @param scope the scope the state holders observe and sync in.
 * @param baseUrl where the backend is reachable from the device, including the API prefix.
 * @return the controller to present.
 */
public fun TicketsViewController(
    scope: CoroutineScope,
    baseUrl: String = "http://localhost:8080/api",
): UIViewController {

    val transport =
        KtorClientTransport(httpClient = kmpHttpClient(Darwin.create()), baseUrls = AppServices.baseUrls(baseUrl))
    val stores = platformOfflineStores(AppServices.STORE_NAME)

    val passwords = IosPasswordManager()

    return ComposeUIViewController {
        // iOS saves and fills passwords itself once the credential fields carry the text content types.
        CompositionLocalProvider(LocalPasswordManager provides passwords) {
            TicketsApp(transport = transport, scope = scope, stores = stores, imageCodec = SkiaImageCodec)
        }
    }
}
