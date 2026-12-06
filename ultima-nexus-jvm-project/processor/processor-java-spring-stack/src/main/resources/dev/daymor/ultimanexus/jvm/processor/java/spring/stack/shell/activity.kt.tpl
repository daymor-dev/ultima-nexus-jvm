package {{androidPackage}}

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.remember
import dev.daymor.ultimanexus.kmp.frontend.AndroidImageCodec
import dev.daymor.ultimanexus.kmp.frontend.AndroidPreferenceStore
import dev.daymor.ultimanexus.kmp.frontend.androidLanguage
import {{compose}}.{{app}}
%if open
import androidx.lifecycle.lifecycleScope
import dev.daymor.ultimanexus.kmp.client.KtorClientTransport
import dev.daymor.ultimanexus.kmp.client.kmpHttpClient
import io.ktor.client.engine.okhttp.OkHttp
import {{compose}}.AppServices
%end
%if offline
import dev.daymor.ultimanexus.kmp.store.platform.StoreHost
import dev.daymor.ultimanexus.kmp.store.platform.android
import dev.daymor.ultimanexus.kmp.store.platform.platformOfflineStores
%end
%if offlineAuth
import {{compose}}.AppServices
%end
%if uploads
import dev.daymor.ultimanexus.kmp.frontend.AndroidFilePicker
%end

/**
 * Hosts the shared screens on Android.
 *
 * Written once by the shell generator and yours from then on. The activity draws edge to edge, as the platform
 * recommends from Android 15, and the shell hands the insets to the content. The emulator reaches the host machine on
 * 10.0.2.2.
%if uploads
 *
 * The file picker is registered before the activity is started, which is why it is not inside `setContent`.
%end
 */
public class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {

        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
%if auth
        val app = application as {{name}}Application
%if redirecting
        app.authorizationBrowser.attach(this)
%end
%end
%if open
        val transport =
            KtorClientTransport(
                httpClient = kmpHttpClient(OkHttp.create()),
                baseUrls = AppServices.baseUrls("http://10.0.2.2:8080/api"),
            )
%end
%if uploads
        val picker = AndroidFilePicker.registerIn(this)
%end

        setContent {
            {{app}}(
%if auth
                transport = app.transport,
                scope = app.scope,
                session = app.session,
%end
%if open
                transport = transport,
                scope = lifecycleScope,
%end
%if offline
                stores =
                    remember {
                        platformOfflineStores(AppServices.STORE_NAME, StoreHost.android(applicationContext))
                    },
%end
                preferences = remember { AndroidPreferenceStore(applicationContext) },
                imageCodec = AndroidImageCodec,
                platformLanguage = androidLanguage(),
%if uploads
                picker = picker,
%end
            )
        }
    }
}
