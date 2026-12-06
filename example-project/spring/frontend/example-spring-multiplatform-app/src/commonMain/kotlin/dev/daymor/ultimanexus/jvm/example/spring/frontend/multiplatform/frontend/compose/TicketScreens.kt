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

package dev.daymor.ultimanexus.jvm.example.spring.frontend.multiplatform.frontend.compose

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.daymor.ultimanexus.jvm.example.spring.frontend.multiplatform.frontend.compose.generated.DefaultTicketDetailScreen
import dev.daymor.ultimanexus.jvm.example.spring.frontend.multiplatform.frontend.compose.generated.DefaultTicketFormScreen
import dev.daymor.ultimanexus.jvm.example.spring.frontend.multiplatform.frontend.compose.generated.DefaultTicketListScreen
import dev.daymor.ultimanexus.kmp.client.KmpStoredFile
import dev.daymor.ultimanexus.kmp.frontend.FilePicker
import dev.daymor.ultimanexus.kmp.frontend.ViewerRoles

/**
 * The `Ticket` list screen.
 *
 * This file is yours: it is written once and never regenerated, so an edit here is kept. Replace the body with your own
 * composable to change the presentation — the state holder, and every behaviour it drives, is unaffected.
 *
 * `onBack` is nullable and forwarded: a null renders no control, which is right for a screen that is the host's start
 * destination and has nowhere to go back to.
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
 * This file is yours: it is written once and never regenerated, so an edit here is kept.
 */
@Composable
public fun TicketDetailScreen(
    state: TicketScreenState,
    id: String,
    onEdit: (String) -> Unit = {},
    picker: FilePicker? = null,
    onOpenFile: (KmpStoredFile) -> Unit = {},
    onBack: () -> Unit = {},
    viewer: ViewerRoles = ViewerRoles.unrestricted(),
    modifier: Modifier = Modifier,
) {
    DefaultTicketDetailScreen(
        state = state,
        id = id,
        onEdit = onEdit,
        picker = picker,
        onOpenFile = onOpenFile,
        onBack = onBack,
        viewer = viewer,
        modifier = modifier,
    )
}

/**
 * The `Ticket` form screen.
 *
 * This file is yours: it is written once and never regenerated, so an edit here is kept.
 */
@Composable
public fun TicketFormScreen(
    state: TicketScreenState,
    id: String? = null,
    onDone: () -> Unit = {},
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    DefaultTicketFormScreen(state = state, id = id, onDone = onDone, onBack = onBack, modifier = modifier)
}
