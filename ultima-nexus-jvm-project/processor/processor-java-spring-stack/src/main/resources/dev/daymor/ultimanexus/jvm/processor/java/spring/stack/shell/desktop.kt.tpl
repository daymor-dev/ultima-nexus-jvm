package {{package}}

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import dev.daymor.ultimanexus.kmp.client.KtorClientTransport
import dev.daymor.ultimanexus.kmp.client.kmpHttpClient
import dev.daymor.ultimanexus.kmp.frontend.FilePreferenceStore
import dev.daymor.ultimanexus.kmp.frontend.SkiaImageCodec
import dev.daymor.ultimanexus.kmp.frontend.desktopLanguage
import {{compose}}.AppServices
import {{compose}}.{{app}}
import io.ktor.client.engine.okhttp.OkHttp
import kotlinx.coroutines.MainScope
%if offline
import dev.daymor.ultimanexus.kmp.store.platform.platformOfflineStores
%end
%if uploads
import androidx.compose.runtime.remember
import dev.daymor.ultimanexus.kmp.frontend.DesktopFilePicker
%end
%if auth
import dev.daymor.ultimanexus.kmp.shell.shellSession
import kotlinx.coroutines.launch
%end

/**
 * Hosts the shared screens in a desktop window.
 *
 * Written once by the shell generator and yours from then on. A desktop application reaches the backend on localhost,
 * unlike the Android emulator, which addresses the host machine as 10.0.2.2.
%if auth
 *
 * The token store is in memory: a desktop JVM has no equivalent of the Android Keystore, and a long-lived credential
 * in a plain file is worse than signing in again.
%end
 */
public fun main() {

    val scope = MainScope()
%if auth
    val session = shellSession(engine = { OkHttp.create() }, apiUrl = API_URL)
    session.keepRenewed(scope)
    scope.launch { session.restore() }
%end
    val transport =
        KtorClientTransport(
            httpClient = kmpHttpClient(OkHttp.create(){{credentials}}),
            baseUrls = AppServices.baseUrls(API_URL),
        )
%if offline
    val stores = platformOfflineStores(AppServices.STORE_NAME)
%end
    val preferences = FilePreferenceStore()

    application {
        Window(onCloseRequest = ::exitApplication, title = "{{name}}") {
            {{app}}(
                transport = transport,
                scope = scope,
%if offline
                stores = stores,
%end
%if auth
                session = session,
%end
                preferences = preferences,
                imageCodec = SkiaImageCodec,
                platformLanguage = desktopLanguage(),
%if uploads
                picker = remember { DesktopFilePicker() },
%end
            )
        }
    }
}

private const val API_URL = "http://localhost:8080/api"
