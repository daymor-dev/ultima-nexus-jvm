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

package dev.daymor.ultimanexus.kmp.frontend

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Edits an ordered list of children in place: a card per row with the child's inputs, buttons to move a row up or down
 * and to remove it, a button to add one, and one button that stores the whole list.
 *
 * The section draws [model] and reports what the person did; it holds no state of its own. The generated state holder
 * of the parent applies each report to the model and stores the list through the parent's endpoint, which asks the
 * parent's own read and write rules again, so a person who may not change the parent sees the refusal here and nothing
 * is stored.
 *
 * ```kotlin
 * ChildrenEditorSection(
 *     heading = uiText("ultima-nexus.field.journal.entries", "Entries"),
 *     model = current.entriesEditor,
 *     onAdd = state::addEntriesRow,
 *     onMove = state::moveEntriesRow,
 *     onRemove = state::removeEntriesRow,
 *     onEdit = state::editEntriesCell,
 *     onSave = { state.saveEntriesEditor(id) },
 *     onRetry = { state.loadEntriesEditor(id) },
 * )
 * ```
 *
 * @param heading what the section is headed with.
 * @param model the working list.
 * @param onAdd adds an empty row at the end.
 * @param onMove moves the row at a place by a step, `-1` towards the start and `1` towards the end.
 * @param onRemove removes the row at a place.
 * @param onEdit changes one input of the row at a place.
 * @param onSave stores the whole list.
 * @param onRetry reads the list again, offered when reading it failed.
 * @param modifier applied to the section.
 */
@Composable
public fun ChildrenEditorSection(
    heading: String,
    model: ChildrenEditorModel,
    onAdd: () -> Unit,
    onMove: (index: Int, step: Int) -> Unit,
    onRemove: (index: Int) -> Unit,
    onEdit: (index: Int, name: String, text: String) -> Unit,
    onSave: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(GAP)) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(modifier = Modifier.weight(1f), text = heading, style = MaterialTheme.typography.titleSmall)
            TextButton(onClick = onAdd, enabled = model.canSave(), modifier = Modifier.pointerCursor(model.canSave())) {
                Text(text = uiText(UiText.ADD))
            }
        }

        when (val load = model.load) {
            is LoadState.Loading -> CircularProgressIndicator()
            is LoadState.Failed ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        modifier = Modifier.weight(1f),
                        text = load.message(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                    if (load.failure.retryable) {
                        TextButton(onClick = onRetry, modifier = Modifier.pointerCursor()) {
                            Text(text = uiText(UiText.TRY_AGAIN))
                        }
                    }
                }
            is LoadState.Idle -> Unit
        }

        model.rows.forEachIndexed { index, row ->
            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(GAP), verticalArrangement = Arrangement.spacedBy(GAP)) {
                    for (field in model.fields) {
                        OutlinedTextField(
                            value = row.values[field.name].orEmpty(),
                            onValueChange = { onEdit(index, field.name, it) },
                            label = { Text(text = field.label + if (field.required) " *" else "") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(GAP)) {
                        TextButton(
                            onClick = { onMove(index, -1) },
                            enabled = index > 0,
                            modifier = Modifier.pointerCursor(index > 0),
                        ) {
                            Text(text = uiText(UiText.MOVE_UP))
                        }
                        TextButton(
                            onClick = { onMove(index, 1) },
                            enabled = index < model.rows.lastIndex,
                            modifier = Modifier.pointerCursor(index < model.rows.lastIndex),
                        ) {
                            Text(text = uiText(UiText.MOVE_DOWN))
                        }
                        TextButton(onClick = { onRemove(index) }, modifier = Modifier.pointerCursor()) {
                            Text(text = uiText(UiText.REMOVE))
                        }
                    }
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(GAP)) {
            TextButton(
                onClick = onSave,
                enabled = model.canSave(),
                modifier = Modifier.pointerCursor(model.canSave()),
            ) {
                Text(text = uiText(UiText.SAVE))
            }
            if (model.saving) {
                CircularProgressIndicator()
            }
            if (model.saved) {
                Text(
                    text = uiText(UiText.CHILDREN_SAVED),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** The space between the parts of the section, and inside a row's card. */
private val GAP = 8.dp
