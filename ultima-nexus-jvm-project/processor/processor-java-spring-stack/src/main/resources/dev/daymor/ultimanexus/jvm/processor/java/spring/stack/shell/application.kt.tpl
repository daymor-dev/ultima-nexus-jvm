package {{androidPackage}}

import android.app.Application
import dev.daymor.ultimanexus.kmp.account.AccountSession
import dev.daymor.ultimanexus.kmp.client.AndroidSilentTokenStore
import dev.daymor.ultimanexus.kmp.client.KtorClientTransport
import dev.daymor.ultimanexus.kmp.client.kmpHttpClient
import dev.daymor.ultimanexus.kmp.shell.shellSession
import {{compose}}.AppServices
import io.ktor.client.engine.okhttp.OkHttp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
%if redirecting
import dev.daymor.ultimanexus.kmp.frontend.AuthTabAuthorizationBrowser
%end

/**
 * Holds what lives as long as the process: the scope, the session and the transport.
 *
 * Written once by the shell generator and yours from then on. Building them in an activity would make them
 * per-activity, and a rotation would drop the session's renewal loop. The tokens are kept sealed with an Android
 * Keystore key, readable without asking the person each time.
 */
public class {{name}}Application : Application() {

    /** The scope the session renews in, cancelled with the process. */
    public val scope: CoroutineScope by lazy { CoroutineScope(SupervisorJob() + Dispatchers.Default) }

    /** Who is signed in, shared by every screen and by the generated clients. */
    public val session: AccountSession by lazy {
        shellSession(
                engine = { OkHttp.create() },
                apiUrl = API_URL,
                store = AndroidSilentTokenStore(applicationContext, "{{store}}-credentials"),
            )
            .also {
                it.keepRenewed(scope)
                scope.launch { it.restore() }
            }
    }

    /** Authenticated by the session itself, so every client shares one set of tokens. */
    public val transport: KtorClientTransport by lazy {
        KtorClientTransport(
            httpClient = kmpHttpClient(OkHttp.create(), credentials = session.credentials),
            baseUrls = AppServices.baseUrls(API_URL),
        )
    }
%if redirecting

    /** Opens the provider sign-in and receives its redirect. */
    public val authorizationBrowser: AuthTabAuthorizationBrowser by lazy { AuthTabAuthorizationBrowser(REDIRECT_URI) }
%end

    private companion object {

        const val API_URL = "http://10.0.2.2:8080/api"
%if redirecting

        const val REDIRECT_URI = "{{redirect}}"
%end
    }
}
