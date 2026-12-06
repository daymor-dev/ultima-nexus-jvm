package {{package}}

import androidx.compose.ui.window.ComposeUIViewController
import dev.daymor.ultimanexus.kmp.client.KtorClientTransport
import dev.daymor.ultimanexus.kmp.client.kmpHttpClient
import dev.daymor.ultimanexus.kmp.frontend.SkiaImageCodec
import {{compose}}.AppServices
import {{compose}}.{{app}}
import io.ktor.client.engine.darwin.Darwin
import kotlinx.coroutines.CoroutineScope
import platform.UIKit.UIViewController
%if offline
import dev.daymor.ultimanexus.kmp.store.platform.platformOfflineStores
%end
%if auth
import dev.daymor.ultimanexus.kmp.shell.shellSession
import kotlinx.coroutines.launch
%end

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
public fun {{name}}ViewController(
    scope: CoroutineScope,
    baseUrl: String = "http://localhost:8080/api",
): UIViewController {

%if auth
    val session = shellSession(engine = { Darwin.create() }, apiUrl = baseUrl)
    session.keepRenewed(scope)
    scope.launch { session.restore() }
%end
    val transport =
        KtorClientTransport(
            httpClient = kmpHttpClient(Darwin.create(){{credentials}}),
            baseUrls = AppServices.baseUrls(baseUrl),
        )
%if offline
    val stores = platformOfflineStores(AppServices.STORE_NAME)
%end

    return ComposeUIViewController {
        {{app}}(
            transport = transport,
            scope = scope,
%if offline
            stores = stores,
%end
%if auth
            session = session,
%end
            imageCodec = SkiaImageCodec,
        )
    }
}
