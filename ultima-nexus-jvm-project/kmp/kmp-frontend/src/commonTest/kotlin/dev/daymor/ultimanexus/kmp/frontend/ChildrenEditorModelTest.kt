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

import dev.daymor.ultimanexus.kmp.client.KmpChildEditor
import dev.daymor.ultimanexus.kmp.client.KmpChildField
import dev.daymor.ultimanexus.kmp.client.KmpChildRow
import dev.daymor.ultimanexus.kmp.client.KmpFailure
import dev.daymor.ultimanexus.kmp.client.KmpFailureKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** Tests the working list of the ordered-children editor: what each change does to it, and when it may be stored. */
class ChildrenEditorModelTest {

    private val title = KmpChildField("title", "Title", true)
    private val note = KmpChildField("note", "Note", false)

    private fun editor(vararg titles: String): KmpChildEditor =
        KmpChildEditor(
            name = "entries",
            label = "Entries",
            fields = listOf(title, note),
            rows = titles.mapIndexed { place, text -> KmpChildRow("id-$place", mapOf("title" to text, "note" to "")) },
        )

    private fun ChildrenEditorModel.titles(): List<String> = rows.map { it.values.getValue("title") }

    @Test
    fun shouldShowWhatTheServerHolds() {
        val model = ChildrenEditorModel.of(editor("Dune", "Emma"))

        assertEquals("Entries", model.label)
        assertEquals(listOf("Dune", "Emma"), model.titles())
        assertEquals(listOf("id-0", "id-1"), model.rows.map { it.id })
        assertEquals(LoadState.Idle, model.load)
        assertFalse(model.saved)
    }

    @Test
    fun shouldAddAnEmptyRowWithNoIdentifierAndEveryInputBlank() {
        val model = ChildrenEditorModel.of(editor("Dune")).added()

        assertEquals(2, model.rows.size)
        assertNull(model.rows.last().id)
        assertEquals(mapOf("title" to "", "note" to ""), model.rows.last().values)
    }

    @Test
    fun shouldMoveARowTowardsTheEndAndBack() {
        val model = ChildrenEditorModel.of(editor("A", "B", "C"))

        assertEquals(listOf("B", "A", "C"), model.moved(0, 1).titles())
        assertEquals(listOf("A", "C", "B"), model.moved(2, -1).titles())
    }

    @Test
    fun shouldKeepTheIdentifierWithTheRowItMoved() {
        val moved = ChildrenEditorModel.of(editor("A", "B")).moved(0, 1)

        assertEquals(listOf("id-1", "id-0"), moved.rows.map { it.id })
    }

    @Test
    fun shouldLeaveTheListAloneWhenARowCannotMoveFurther() {
        val model = ChildrenEditorModel.of(editor("A", "B"))

        assertSame(model, model.moved(0, -1))
        assertSame(model, model.moved(1, 1))
        assertSame(model, model.moved(5, 1))
    }

    @Test
    fun shouldRemoveTheRowAtAPlace() {
        val model = ChildrenEditorModel.of(editor("A", "B", "C")).removed(1)

        assertEquals(listOf("A", "C"), model.titles())
        assertSame(model, model.removed(9))
    }

    @Test
    fun shouldChangeOneInputOfOneRowOnly() {
        val model = ChildrenEditorModel.of(editor("A", "B")).edited(1, "note", "second")

        assertEquals("second", model.rows[1].values.getValue("note"))
        assertEquals("B", model.rows[1].values.getValue("title"))
        assertEquals("", model.rows[0].values.getValue("note"))
        assertEquals("id-1", model.rows[1].id)
    }

    @Test
    fun shouldNoLongerSayItIsStoredOnceTheListChanges() {
        val stored = ChildrenEditorModel.of(editor("A")).replacedBy(editor("A"), stored = true)

        assertTrue(stored.saved)
        assertFalse(stored.edited(0, "title", "B").saved)
        assertFalse(stored.added().saved)
        assertFalse(stored.removed(0).saved)
    }

    @Test
    fun shouldBeStorableOnlyOnceReadAndWhileNothingIsInFlight() {
        val model = ChildrenEditorModel.of(editor("A"))
        val failure = LoadState.Failed(KmpFailure(KmpFailureKind.UNKNOWN))

        assertTrue(model.canSave())
        assertFalse(ChildrenEditorModel().canSave(), "nothing has been read yet")
        assertFalse(model.storing().canSave())
        assertFalse(model.loading().canSave())
        assertTrue(model.failed(failure).canSave(), "a store that failed can be pressed again")
        assertFalse(ChildrenEditorModel().failed(failure).canSave(), "a read that failed has nothing to store")
    }

    @Test
    fun shouldKeepTheRowsWhenStoringFailsSoNothingTypedIsLost() {
        val failure = LoadState.Failed(KmpFailure(KmpFailureKind.UNKNOWN))
        val model = ChildrenEditorModel.of(editor("A")).edited(0, "title", "Typed").storing().failed(failure)

        assertEquals(listOf("Typed"), model.titles())
        assertEquals(failure, model.load)
        assertFalse(model.saving)
    }
}
