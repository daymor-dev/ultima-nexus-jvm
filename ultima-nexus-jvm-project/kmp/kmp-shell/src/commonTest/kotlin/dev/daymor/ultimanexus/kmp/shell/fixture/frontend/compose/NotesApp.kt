package dev.daymor.ultimanexus.kmp.shell.fixture.frontend.compose

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController
import dev.daymor.ultimanexus.kmp.account.AccountSession
import dev.daymor.ultimanexus.kmp.account.AccountSessionState
import dev.daymor.ultimanexus.kmp.account.SessionEndReason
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
import dev.daymor.ultimanexus.kmp.shell.SessionGate
import dev.daymor.ultimanexus.kmp.shell.ShellTab
import dev.daymor.ultimanexus.kmp.shell.fixture.bundle.OfflineData
import dev.daymor.ultimanexus.kmp.shell.fixture.client.kmp.NoteClient
import dev.daymor.ultimanexus.kmp.shell.ownsAnyOf
import dev.daymor.ultimanexus.kmp.store.InMemoryOfflineStoreFactory
import dev.daymor.ultimanexus.kmp.store.OfflineStoreFactory
import kotlinx.coroutines.CoroutineScope

/**
 * The composition root of the Notes application.
 *
 * Written once by the shell generator and yours from then on: edit it freely. It provides the appearance, the language
 * and the image codec above the theme and mounts the generated screens of every entity in the shell, one tab each.
 * The application is composed only while the session is signed in.
 * The platform entry points call this and differ only in how they host it.
 *
 * Roles decide only what is drawn; the server authorises every call again.
 *
 * @param transport how the generated clients reach the backend.
 * @param scope the scope the state holders observe and sync in.
 * @param session who is signed in. The application is composed only while it is signed in.
 * @param stores where the offline data is kept; make it with `platformOfflineStores`.
 * @param preferences where the light/dark and language choices are kept between launches.
 * @param imageCodec how this platform decodes a picture, or `null` where it cannot.
 * @param platformLanguage the device's own language tag, or `null` where it cannot be read.
 * @param picker how this platform asks for a file, or `null` where it cannot.
 * @param onNavHostReady runs once the navigation host exists, for as long as it does; the browser binds its history to
 *   the controller here.
 */
@Composable
public fun NotesApp(
    transport: KmpClientTransport,
    scope: CoroutineScope,
    session: AccountSession,
    stores: OfflineStoreFactory = InMemoryOfflineStoreFactory(),
    preferences: PreferenceStore = InMemoryPreferenceStore(),
    imageCodec: ImageCodec? = null,
    platformLanguage: String? = null,
    picker: FilePicker? = null,
    onNavHostReady: suspend (NavController) -> Unit = {},
) {
    val data by
        produceState<OfflineData?>(initialValue = null, transport, stores) {
            value = OfflineData.open(transport, stores)
        }
    val offline = data ?: return

    // What the previous person synced is dropped the moment nobody is signed in, so the next person never sees it and
    // their queued edits are never pushed under another credential.
    LaunchedEffect(offline, session) {
        session.state.collect { state ->
            if (state is AccountSessionState.SignedOut) {
                offline.forgetLocalData()
            }
        }
    }
    val appearance = remember(preferences, scope) { AppearanceState(scope, preferences).also { it.restore() } }
    val chosenAppearance by appearance.appearance.collectAsState()
    val language: UiLanguage? = null
    val offered = emptyList<UiLanguage>()
    val chooseLanguage: (UiLanguage) -> Unit = {}

    CompositionLocalProvider(LocalImageCodec provides imageCodec) {
        ProvideAppearance(appearance) {
                AppTheme {
                    SessionGate(
                        session = session,
                        wait = { Box(Modifier.fillMaxSize()) },
                        signedOut = { reason -> SignedOutNotice(reason) },
                    ) { viewer ->
                        NotesContent(
                            offline = offline,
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
                }
        }
    }
}

@Composable
private fun NotesContent(
    offline: OfflineData,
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
    val noteState = remember(offline, scope) { NoteScreenState(repository = offline.note, scope = scope) }
    val tabs = remember {
        listOf(
            ShellTab(
                NoteRoutes.List,
                "Note",
                owns = ownsAnyOf(NoteRoutes.List::class, NoteRoutes.Detail::class, NoteRoutes.Form::class),
            ),
        )
    }

    AppShell(
        navController = navController,
        startDestination = NoteRoutes.List,
        title = "Notes",
        tabs = tabs,
        viewer = viewer,
        language = language,
        offeredLanguages = offered,
        onChooseLanguage = onChooseLanguage,
        appearance = appearance,
        onChooseAppearance = onChooseAppearance,
    ) {
        NoteGraph(navController, noteState, viewer)
    }
    LaunchedEffect(navController) { onNavHostReady(navController) }
}

@Composable
private fun SignedOutNotice(reason: SessionEndReason?) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(if (reason == null) "Sign in to continue." else "Your session has ended. Sign in to continue.")
    }
}
