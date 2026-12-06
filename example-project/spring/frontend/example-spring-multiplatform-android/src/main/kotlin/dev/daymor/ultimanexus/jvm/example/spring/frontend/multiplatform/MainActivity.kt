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

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.remember
import androidx.lifecycle.lifecycleScope
import dev.daymor.ultimanexus.jvm.example.spring.frontend.multiplatform.frontend.compose.AppServices
import dev.daymor.ultimanexus.jvm.example.spring.frontend.multiplatform.frontend.compose.TicketsApp
import dev.daymor.ultimanexus.kmp.client.KtorClientTransport
import dev.daymor.ultimanexus.kmp.client.kmpHttpClient
import dev.daymor.ultimanexus.kmp.frontend.AndroidFilePicker
import dev.daymor.ultimanexus.kmp.frontend.AndroidImageCodec
import dev.daymor.ultimanexus.kmp.frontend.AndroidPreferenceStore
import dev.daymor.ultimanexus.kmp.frontend.androidLanguage
import dev.daymor.ultimanexus.kmp.store.platform.StoreHost
import dev.daymor.ultimanexus.kmp.store.platform.android
import dev.daymor.ultimanexus.kmp.store.platform.platformOfflineStores
import io.ktor.client.engine.okhttp.OkHttp

/**
 * Hosts the shared screens on Android.
 *
 * Written once by the shell generator and yours from then on. The activity draws edge to edge, as the platform
 * recommends from Android 15, and the shell hands the insets to the content. The emulator reaches the host machine on
 * 10.0.2.2.
 *
 * The file picker is registered before the activity is started, which is why it is not inside `setContent`.
 */
public class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {

        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val transport =
            KtorClientTransport(
                httpClient = kmpHttpClient(OkHttp.create()),
                baseUrls = AppServices.baseUrls("http://10.0.2.2:8080/api"),
            )
        val picker = AndroidFilePicker.registerIn(this)

        setContent {
            TicketsApp(
                transport = transport,
                scope = lifecycleScope,
                stores =
                    remember {
                        platformOfflineStores(AppServices.STORE_NAME, StoreHost.android(applicationContext))
                    },
                preferences = remember { AndroidPreferenceStore(applicationContext) },
                imageCodec = AndroidImageCodec,
                platformLanguage = androidLanguage(),
                picker = picker,
            )
        }
    }
}
