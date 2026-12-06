package dev.daymor.ultimanexus.kmp.frontend.generated

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.daymor.ultimanexus.kmp.frontend.LoadState
import dev.daymor.ultimanexus.kmp.frontend.UiIcons
import dev.daymor.ultimanexus.kmp.frontend.UiText
import dev.daymor.ultimanexus.kmp.frontend.ViewerRoles
import dev.daymor.ultimanexus.kmp.frontend.pointerCursor
import dev.daymor.ultimanexus.kmp.frontend.uiText

/**
 * The `Ticket` list screen.
 *
 * Do not edit; regenerated on every build. Change the presentation in the
 * `TicketScreens.kt` beside this package, which is yours to edit.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
public fun DefaultTicketListScreen(
    state: TicketScreenState,
    onOpen: (String) -> Unit = {},
    onCreate: () -> Unit = {},
    onBack: (() -> Unit)? = null,
    viewer: ViewerRoles = ViewerRoles.unrestricted(),
    topBar: (@Composable () -> Unit)? = {
        ScreenTopBar(title = uiText("ultima-nexus.entity.ticket", "Tickets"), onBack = onBack)
    },
    modifier: Modifier = Modifier,
) {
    val current by state.state.collectAsState()

    LaunchedEffect(Unit) { state.refresh() }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = { topBar?.invoke() },
        floatingActionButton = {
            if (viewer.canPerform(emptySet())) {
                ExtendedFloatingActionButton(
                    onClick = onCreate,
                    modifier = Modifier.pointerCursor(),
                    content = { Text(text = uiText(UiText.NEW)) },
                )
            }
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {

            when (val load = current.load) {
                is LoadState.Loading -> LoadingState()
                is LoadState.Failed -> MessageState(text = load.message())
                is LoadState.Idle -> if (current.items.isEmpty()) {
                    MessageState(text = uiText(UiText.EMPTY))
                } else {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(current.items) { item ->
                    ListItem(
                        modifier = Modifier.pointerCursor().clickable { item.id?.let(onOpen) },
                        headlineContent = { Text(text = (item.title ?: "")) },
                                        supportingContent = { Text(text = listOf((item.priority?.toString() ?: ""), (item.urgent?.toString() ?: "")).filter { it.isNotBlank() }.joinToString(" · ")) },
                    )
                    HorizontalDivider()
                        }
                    }
                }
            }
        }
    }
}

/**
 * The `Ticket` detail screen.
 *
 * Do not edit; regenerated on every build. Change the presentation in the
 * `TicketScreens.kt` beside this package, which is yours to edit.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
public fun DefaultTicketDetailScreen(
    state: TicketScreenState,
    id: String,
    onEdit: (String) -> Unit = {},
    onBack: () -> Unit = {},
    viewer: ViewerRoles = ViewerRoles.unrestricted(),
    topBar: (@Composable () -> Unit)? = {
        ScreenTopBar(
            title = uiText("ultima-nexus.entity.ticket", "Tickets"),
            onBack = { state.clearSelection(); onBack() },
        )
    },
    modifier: Modifier = Modifier,
) {
    val current by state.state.collectAsState()

    LaunchedEffect(id) { state.select(id) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = { topBar?.invoke() },
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (val load = current.load) {
                is LoadState.Loading -> LoadingState()
                is LoadState.Failed -> MessageState(text = load.message())
                is LoadState.Idle -> current.selected?.let { item ->
                Column {
                    Text(text = uiText("ultima-nexus.field.ticket.title", "Title"), style = MaterialTheme.typography.labelSmall)
                    Text(text = (item.title ?: ""), style = MaterialTheme.typography.bodyLarge)
                }
                Column {
                    Text(text = uiText("ultima-nexus.field.ticket.priority", "Priority"), style = MaterialTheme.typography.labelSmall)
                    Text(text = (item.priority?.toString() ?: ""), style = MaterialTheme.typography.bodyLarge)
                }
                Column {
                    Text(text = uiText("ultima-nexus.field.ticket.urgent", "Urgent"), style = MaterialTheme.typography.labelSmall)
                    Text(text = (item.urgent?.toString() ?: ""), style = MaterialTheme.typography.bodyLarge)
                }
            }
            }


            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (viewer.canPerform(emptySet())) {
                    TextButton(onClick = { onEdit(id) }, modifier = Modifier.pointerCursor()) {
                        Text(text = uiText(UiText.EDIT))
                    }
                }
                if (viewer.canPerform(emptySet())) {
                    TextButton(
                        onClick = { state.delete(id); state.clearSelection(); onBack() },
                        modifier = Modifier.pointerCursor(),
                    ) {
                        Text(text = uiText(UiText.DELETE))
                    }
                }
        }
        }
    }
}

/**
 * The `Ticket` create-and-edit form.
 *
 * Do not edit; regenerated on every build. Change the presentation in the
 * `TicketScreens.kt` beside this package, which is yours to edit.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
public fun DefaultTicketFormScreen(
    state: TicketScreenState,
    id: String? = null,
    onDone: () -> Unit = {},
    onBack: (() -> Unit)? = null,
    viewer: ViewerRoles = ViewerRoles.unrestricted(),
    topBar: (@Composable () -> Unit)? = {
        ScreenTopBar(title = uiText("ultima-nexus.entity.ticket", "Tickets"), onBack = onBack)
    },
    modifier: Modifier = Modifier,
) {
    val current by state.state.collectAsState()
    val form = current.form

    LaunchedEffect(id) { id?.let(state::edit) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = { topBar?.invoke() },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
        if (viewer.canPerform(setOf("AGENT"))) {
            OutlinedTextField(
                value = form.title,
                onValueChange = { state.editTitle(it) },
                label = { Text(text = uiText("ultima-nexus.field.ticket.title", "Title") + if (id == null) " *" else "") },
                isError = form.errors.containsKey("title"),
                modifier = Modifier.fillMaxWidth(),
            )
                form.errors["title"]?.let { error ->
                    Text(
                        text = uiText(error.message),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
        }
        OutlinedTextField(
            value = form.priority,
            onValueChange = { state.editPriority(it) },
            label = { Text(text = uiText("ultima-nexus.field.ticket.priority", "Priority")) },
            isError = form.errors.containsKey("priority"),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
        )
            form.errors["priority"]?.let { error ->
                Text(
                    text = uiText(error.message),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        Row(modifier = Modifier.fillMaxWidth()) {
            Checkbox(
                checked = form.urgent,
                onCheckedChange = { state.editUrgent(it) },
                modifier = Modifier.pointerCursor(),
            )
            Text(text = uiText("ultima-nexus.field.ticket.urgent", "Urgent"))
        }

            if (current.load is LoadState.Failed) {
                MessageState(text = (current.load as LoadState.Failed).message())
            }

        val restrictedCreateBlockers = listOfNotNull(
            uiText("ultima-nexus.field.ticket.title", "Title").takeUnless { viewer.canPerform(setOf("AGENT")) },
        )
        if (id == null && restrictedCreateBlockers.isNotEmpty()) {
            Text(
                text = uiText(UiText.CREATE_RESTRICTED) + " " + restrictedCreateBlockers.joinToString(", "),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        } else {
            // onDone runs from submit's success callback rather than beside it, so the screen
            // only navigates away once the save landed — never off an invalid form or a failure.
            Button(
                enabled = !current.saving,
                onClick = { state.submit { onDone() } },
                modifier = Modifier.pointerCursor(!current.saving),
            ) {
                Text(text = uiText(UiText.SAVE))
            }
        }
        }
    }
}

/**
 * The bar each screen renders unless its host passes one of its own.
 *
 * Hoisted into a slot because a generated screen nested under an application's own
 * scaffold would otherwise show two bars, one above the other. Passing `null` for
 * `topBar` renders none, which is what a host that already has a bar wants; the
 * default keeps a screen used on its own looking exactly as before.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScreenTopBar(title: String, onBack: (() -> Unit)?) {
    TopAppBar(
        title = { Text(text = title) },
        navigationIcon = { BackAffordance(onBack) },
    )
}

/**
 * The one way back, shared by the list, the form and the detail so the three cannot drift.
 *
 * A null callback renders nothing rather than a dead control: a screen that is the
 * application's own root has nowhere to go back to, and an arrow that does nothing is
 * worse than no arrow.
 */
@Composable
private fun BackAffordance(onBack: (() -> Unit)?) {
    if (onBack != null) {
        IconButton(onClick = onBack, modifier = Modifier.pointerCursor()) {
            Icon(
                imageVector = UiIcons.ArrowBack,
                contentDescription = uiText(UiText.BACK),
            )
        }
    }
}

@Composable
private fun LoadingState() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}

/**
 * The one place a screen has nothing to show, whether because it failed or because there is
 * genuinely nothing. Both are centred rather than pinned to the top, so neither reads as a
 * list that has not finished loading.
 */
@Composable
private fun MessageState(text: String) {
    Box(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
