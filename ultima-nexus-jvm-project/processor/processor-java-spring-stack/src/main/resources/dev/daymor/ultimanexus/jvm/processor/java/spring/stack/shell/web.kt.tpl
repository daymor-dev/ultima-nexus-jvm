package {{package}}

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import dev.daymor.ultimanexus.kmp.client.KtorClientTransport
import dev.daymor.ultimanexus.kmp.client.kmpHttpClient
import dev.daymor.ultimanexus.kmp.frontend.BrowserPreferenceStore
import dev.daymor.ultimanexus.kmp.frontend.SkiaImageCodec
import dev.daymor.ultimanexus.kmp.frontend.bindToBrowserHistory
import dev.daymor.ultimanexus.kmp.frontend.browserLanguage
import {{compose}}.AppServices
import {{compose}}.{{app}}
import io.ktor.client.engine.js.Js
import kotlinx.coroutines.MainScope
%if offline
import dev.daymor.ultimanexus.kmp.store.platform.platformOfflineStores
%end
%if uploads
import dev.daymor.ultimanexus.kmp.frontend.BrowserFilePicker
%end
%if auth
import dev.daymor.ultimanexus.kmp.shell.shellSession
import kotlinx.coroutines.launch
%end

/**
 * Hosts the shared screens in a browser.
 *
 * Written once by the shell generator and yours from then on. The base URL is a same-origin path, because a browser
 * refuses a cross-origin request the backend has not allowed. The container id has to match the one in the page that
 * loads the bundle: a mismatch renders an empty page rather than failing.
%if auth
 *
 * The session is a cookie session: the refresh token is an `HttpOnly` cookie the page cannot read, and the in-memory
 * store holds only the access token.
%end
 */
@OptIn(ExperimentalComposeUiApi::class)
public fun main() {

    val scope = MainScope()
%if auth
    val session = shellSession(engine = { Js.create() }, apiUrl = API_URL, cookieSession = true)
    session.keepRenewed(scope)
    scope.launch { session.restore() }
%end
    val transport =
        KtorClientTransport(
            httpClient = kmpHttpClient(Js.create(){{credentials}}),
            baseUrls = AppServices.baseUrls(API_URL),
        )
%if offline
    val stores = platformOfflineStores(AppServices.STORE_NAME)
%end
    val preferences = BrowserPreferenceStore()

    ComposeViewport(viewportContainerId = "composeApp") {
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
            platformLanguage = browserLanguage(),
%if uploads
            picker = BrowserFilePicker(),
%end
            onNavHostReady = { navController -> navController.bindToBrowserHistory() },
        )
    }
}

private const val API_URL = "/api"
