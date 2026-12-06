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

import androidx.compose.runtime.Immutable
import dev.daymor.ultimanexus.kmp.client.KmpChildEditor
import dev.daymor.ultimanexus.kmp.client.KmpChildField
import dev.daymor.ultimanexus.kmp.client.KmpChildRow

/**
 * The working list of an ordered-children editor: the rows as a person has shaped them, and where loading and storing
 * them stands.
 *
 * Adding, moving, editing and removing a row only change this list; nothing reaches the server until it is stored, and
 * storing sends the whole list at once. Every change returns a new model, so a state holder keeps it in its observable
 * state and a screen redraws from it.
 *
 * ```kotlin
 * var model = ChildrenEditorModel.of(editor)
 * model = model.added().edited(index = 0, name = "title", text = "Dune").moved(index = 0, step = 1)
 * ```
 *
 * @property label the heading the editor is shown under.
 * @property fields the inputs of a row, in the order they are shown.
 * @property rows the working list, in order.
 * @property load whether the list is being read from the server, or could not be.
 * @property saving whether the list is being stored.
 * @property saved whether the list on screen is the one the server last stored.
 */
// Immutable rather than a data class with List components alone: Compose treats a type holding a List as unstable
// and would redraw the editor on every state change of its screen.
@Immutable
public data class ChildrenEditorModel(
    val label: String = "",
    val fields: List<KmpChildField> = emptyList(),
    val rows: List<KmpChildRow> = emptyList(),
    val load: LoadState = LoadState.Idle,
    val saving: Boolean = false,
    val saved: Boolean = false,
) {

    /**
     * The same list, marked as being read.
     *
     * @return the model with a load in flight.
     */
    public fun loading(): ChildrenEditorModel = copy(load = LoadState.Loading)

    /**
     * The same list, marked as having failed to load or store.
     *
     * @param failure why it failed.
     * @return the model carrying the failure, with nothing in flight.
     */
    public fun failed(failure: LoadState.Failed): ChildrenEditorModel =
        copy(load = failure, saving = false, saved = false)

    /**
     * The same list, marked as being stored.
     *
     * @return the model with a store in flight.
     */
    public fun storing(): ChildrenEditorModel = copy(load = LoadState.Idle, saving = true, saved = false)

    /**
     * Whether the list can be stored now: it has been read, and nothing is in flight. A list whose last store failed
     * can be stored again, which is why a failure alone does not stop it.
     *
     * @return `false` while loading, while storing, or before the first read.
     */
    public fun canSave(): Boolean = !saving && load !is LoadState.Loading && fields.isNotEmpty()

    /**
     * Replaces the list with what the server holds.
     *
     * @param editor what the server answered with.
     * @param stored whether the answer is to a store, which the screen then says.
     * @return the model showing the server's list.
     */
    public fun replacedBy(editor: KmpChildEditor, stored: Boolean = false): ChildrenEditorModel =
        ChildrenEditorModel(
            label = editor.label,
            fields = editor.fields,
            rows = editor.rows,
            load = LoadState.Idle,
            saving = false,
            saved = stored,
        )

    /**
     * Adds an empty row at the end.
     *
     * @return the model with one more row.
     */
    public fun added(): ChildrenEditorModel =
        changed(rows + KmpChildRow(values = fields.associate { field -> field.name to "" }))

    /**
     * Moves a row towards the start or the end, leaving the list as it is when the row is already there.
     *
     * @param index the row's place.
     * @param step `-1` towards the start, `1` towards the end.
     * @return the model with the row moved.
     */
    public fun moved(index: Int, step: Int): ChildrenEditorModel {
        val target = index + step

        if (index !in rows.indices || target !in rows.indices) {
            return this
        }
        val reordered = rows.toMutableList()
        reordered[index] = rows[target]
        reordered[target] = rows[index]

        return changed(reordered)
    }

    /**
     * Removes a row.
     *
     * @param index the row's place.
     * @return the model without the row.
     */
    public fun removed(index: Int): ChildrenEditorModel {
        if (index !in rows.indices) {
            return this
        }

        return changed(rows.filterIndexed { place, _ -> place != index })
    }

    /**
     * Changes one input of one row.
     *
     * @param index the row's place.
     * @param name the input's name.
     * @param text what the input now holds.
     * @return the model with the input changed.
     */
    public fun edited(index: Int, name: String, text: String): ChildrenEditorModel {
        if (index !in rows.indices) {
            return this
        }
        val row = rows[index]

        return changed(
            rows.mapIndexed { place, other ->
                if (place == index) row.copy(values = row.values + (name to text)) else other
            }
        )
    }

    private fun changed(rows: List<KmpChildRow>): ChildrenEditorModel = copy(rows = rows, saved = false)

    public companion object {

        /**
         * The model showing what the server holds.
         *
         * @param editor what the server answered with.
         * @return the model, with nothing in flight.
         */
        public fun of(editor: KmpChildEditor): ChildrenEditorModel = ChildrenEditorModel().replacedBy(editor)
    }
}
