package dev.daymor.ultimanexus.kmp.frontend.generated

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.daymor.ultimanexus.kmp.frontend.ViewerRoles

/**
 * The `Ticket` list screen.
 *
 * This file is yours: it is written once and never regenerated, so an edit
 * here is kept. Replace the body with your own composable to change the
 * presentation — the state holder, and every behaviour it drives, is
 * unaffected.
 *
 * `onBack` is nullable and forwarded: a null renders no control, which is
 * right for a screen that is the host's start destination and has nowhere
 * to go back to.
 */
@Composable
public fun TicketListScreen(
    state: TicketScreenState,
    onOpen: (String) -> Unit = {},
    onCreate: () -> Unit = {},
    onBack: (() -> Unit)? = null,
    viewer: ViewerRoles = ViewerRoles.unrestricted(),
    modifier: Modifier = Modifier,
) {
    DefaultTicketListScreen(
        state = state,
        onOpen = onOpen,
        onCreate = onCreate,
        onBack = onBack,
        viewer = viewer,
        modifier = modifier,
    )
}

/**
 * The `Ticket` detail screen.
 *
 * This file is yours: it is written once and never regenerated, so an edit
 * here is kept.
 */
@Composable
public fun TicketDetailScreen(
    state: TicketScreenState,
    id: String,
    onEdit: (String) -> Unit = {},
    onBack: () -> Unit = {},
    viewer: ViewerRoles = ViewerRoles.unrestricted(),
    modifier: Modifier = Modifier,
) {
    DefaultTicketDetailScreen(
        state = state,
        id = id,
        onEdit = onEdit,
        onBack = onBack,
        viewer = viewer,
        modifier = modifier,
    )
}

/**
 * The `Ticket` form screen.
 *
 * This file is yours: it is written once and never regenerated, so an edit
 * here is kept.
 */
@Composable
public fun TicketFormScreen(
    state: TicketScreenState,
    id: String? = null,
    onDone: () -> Unit = {},
    onBack: (() -> Unit)? = null,
    viewer: ViewerRoles = ViewerRoles.unrestricted(),
    modifier: Modifier = Modifier,
) {
    DefaultTicketFormScreen(
        state = state,
        id = id,
        onDone = onDone,
        onBack = onBack,
        viewer = viewer,
        modifier = modifier,
    )
}
