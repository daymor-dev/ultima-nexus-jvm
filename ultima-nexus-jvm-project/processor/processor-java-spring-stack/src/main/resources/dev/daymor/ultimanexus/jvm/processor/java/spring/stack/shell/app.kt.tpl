package {{compose}}

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController
import dev.daymor.ultimanexus.kmp.client.KmpClientTransport
import dev.daymor.ultimanexus.kmp.frontend.AppearanceState
import dev.daymor.ultimanexus.kmp.frontend.FilePicker
import dev.daymor.ultimanexus.kmp.frontend.ImageCodec
import dev.daymor.ultimanexus.kmp.frontend.InMemoryPreferenceStore
import dev.daymor.ultimanexus.kmp.frontend.LocalImageCodec
import dev.daymor.ultimanexus.kmp.frontend.PreferenceStore
import dev.daymor.ultimanexus.kmp.frontend.ProvideAppearance
import dev.daymor.ultimanexus.kmp.frontend.UiAppearance
import dev.daymor.ultimanexus.kmp.frontend.UiLanguage
import dev.daymor.ultimanexus.kmp.frontend.ViewerRoles
import dev.daymor.ultimanexus.kmp.shell.AppShell
import dev.daymor.ultimanexus.kmp.shell.ShellTab
import dev.daymor.ultimanexus.kmp.shell.ownsAnyOf
import kotlinx.coroutines.CoroutineScope
%each screens
%if foreign
import {{composePackage}}.{{entity}}Graph
import {{composePackage}}.{{entity}}Routes
import {{composePackage}}.{{entity}}ScreenState
%end
import {{package}}.client.kmp.{{entity}}Client
%end
%if translated
import {{translations}}
import dev.daymor.ultimanexus.kmp.frontend.LanguageState
import dev.daymor.ultimanexus.kmp.frontend.ProvideUiText
%end
%if offline
import androidx.compose.runtime.produceState
%if offlineForeign
import {{offlinePackage}}.OfflineData
%end
import dev.daymor.ultimanexus.kmp.store.InMemoryOfflineStoreFactory
import dev.daymor.ultimanexus.kmp.store.OfflineStoreFactory
%end
%if auth
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import dev.daymor.ultimanexus.kmp.account.AccountSession
import dev.daymor.ultimanexus.kmp.account.SessionEndReason
import dev.daymor.ultimanexus.kmp.shell.SessionGate
%end
%if authOffline
import dev.daymor.ultimanexus.kmp.account.AccountSessionState
%end

/**
 * The composition root of the {{name}} application.
 *
 * Written once by the shell generator and yours from then on: edit it freely. It provides the appearance, the language
 * and the image codec above the theme and mounts the generated screens of every entity in the shell, one tab each.
 * {{gateText}}
 * The platform entry points call this and differ only in how they host it.
 *
 * Roles decide only what is drawn; the server authorises every call again.
 *
 * @param transport how the generated clients reach the backend.
 * @param scope the scope the state holders observe and sync in.
%if auth
 * @param session who is signed in. The application is composed only while it is signed in.
%end
%if offline
 * @param stores where the offline data is kept; make it with `platformOfflineStores`.
%end
%if open
 * @param viewer the roles the current user carries; withholding a button is a courtesy.
%end
 * @param preferences where the light/dark and language choices are kept between launches.
 * @param imageCodec how this platform decodes a picture, or `null` where it cannot.
 * @param platformLanguage the device's own language tag, or `null` where it cannot be read.
 * @param picker how this platform asks for a file, or `null` where it cannot.
 * @param onNavHostReady runs once the navigation host exists, for as long as it does; the browser binds its history to
 *   the controller here.
 */
@Composable
public fun {{app}}(
    transport: KmpClientTransport,
    scope: CoroutineScope,
%if auth
    session: AccountSession,
%end
%if offline
    stores: OfflineStoreFactory = InMemoryOfflineStoreFactory(),
%end
%if open
    viewer: ViewerRoles = ViewerRoles.unrestricted(),
%end
    preferences: PreferenceStore = InMemoryPreferenceStore(),
    imageCodec: ImageCodec? = null,
    platformLanguage: String? = null,
    picker: FilePicker? = null,
    onNavHostReady: suspend (NavController) -> Unit = {},
) {
%if offline
    val data by
        produceState<OfflineData?>(initialValue = null, transport, stores) {
            value = OfflineData.open(transport, stores)
        }
    val offline = data ?: return
%end
%if authOffline

    // What the previous person synced is dropped the moment nobody is signed in, so the next person never sees it and
    // their queued edits are never pushed under another credential.
    LaunchedEffect(offline, session) {
        session.state.collect { state ->
            if (state is AccountSessionState.SignedOut) {
                offline.forgetLocalData()
            }
        }
    }
%end
    val appearance = remember(preferences, scope) { AppearanceState(scope, preferences).also { it.restore() } }
    val chosenAppearance by appearance.appearance.collectAsState()
%if translated
    val languages =
        remember(preferences, scope, platformLanguage) {
            LanguageState(scope, Translations.catalogue.offered, preferences, platformLanguage).also { it.restore() }
        }
    val language by languages.language.collectAsState()
    val offered = languages.offered
    val chooseLanguage: (UiLanguage) -> Unit = languages::choose
%end
%if untranslated
    val language: UiLanguage? = null
    val offered = emptyList<UiLanguage>()
    val chooseLanguage: (UiLanguage) -> Unit = {}
%end

    CompositionLocalProvider(LocalImageCodec provides imageCodec) {
        ProvideAppearance(appearance) {
%if translated
            ProvideUiText(Translations.catalogue, language) {
%end
                AppTheme {
%if auth
                    SessionGate(
                        session = session,
                        wait = { Box(Modifier.fillMaxSize()) },
                        signedOut = { reason -> SignedOutNotice(reason) },
                    ) { viewer ->
                        {{name}}Content(
%if offline
                            offline = offline,
%end
                            transport = transport,
                            scope = scope,
                            viewer = viewer,
                            picker = picker,
                            language = language,
                            offered = offered,
                            onChooseLanguage = chooseLanguage,
                            appearance = chosenAppearance,
                            onChooseAppearance = appearance::choose,
                            onNavHostReady = onNavHostReady,
                        )
                    }
%end
%if open
                    {{name}}Content(
%if offline
                        offline = offline,
%end
                        transport = transport,
                        scope = scope,
                        viewer = viewer,
                        picker = picker,
                        language = language,
                        offered = offered,
                        onChooseLanguage = chooseLanguage,
                        appearance = chosenAppearance,
                        onChooseAppearance = appearance::choose,
                        onNavHostReady = onNavHostReady,
                    )
%end
                }
%if translated
            }
%end
        }
    }
}

@Composable
private fun {{name}}Content(
%if offline
    offline: OfflineData,
%end
    transport: KmpClientTransport,
    scope: CoroutineScope,
    viewer: ViewerRoles,
    picker: FilePicker?,
    language: UiLanguage?,
    offered: List<UiLanguage>,
    onChooseLanguage: (UiLanguage) -> Unit,
    appearance: UiAppearance,
    onChooseAppearance: (UiAppearance) -> Unit,
    onNavHostReady: suspend (NavController) -> Unit,
) {
    val navController = rememberNavController()
%each screens
{{state}}
%end
    val tabs = remember {
        listOf(
%each screens
            ShellTab(
                {{entity}}Routes.List,
                "{{entity}}",
                owns = ownsAnyOf({{entity}}Routes.List::class, {{entity}}Routes.Detail::class, {{entity}}Routes.Form::class),
            ),
%end
        )
    }

    AppShell(
        navController = navController,
        startDestination = {{first}}Routes.List,
        title = "{{name}}",
        tabs = tabs,
        viewer = viewer,
        language = language,
        offeredLanguages = offered,
        onChooseLanguage = onChooseLanguage,
        appearance = appearance,
        onChooseAppearance = onChooseAppearance,
    ) {
%each screens
        {{entity}}Graph(navController, {{variable}}, viewer{{graphPicker}})
%end
    }
    LaunchedEffect(navController) { onNavHostReady(navController) }
}
%if auth

@Composable
private fun SignedOutNotice(reason: SessionEndReason?) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(if (reason == null) "Sign in to continue." else "Your session has ended. Sign in to continue.")
    }
}
%end
