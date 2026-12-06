/*
 * Copyright (C) 2025 daymor.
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

package dev.daymor.ultimanexus.kmp.store

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** What the user sees of a queue laid over the stored rows. */
class PendingOverlayTest {

    private data class Row(val id: String, val name: String)

    // The body of a queued change is the new name, which is all this entity has.
    private val overlay =
        PendingOverlay<Row>({ it.id }) { write, current ->
            if (write.body == "unreadable") null else Row(current?.id ?: write.id, write.body.orEmpty())
        }

    private fun write(kind: PendingWriteKind, id: String, body: String? = null) =
        PendingWrite(entity = "Row", id = id, kind = kind, body = body)

    @Test
    fun shouldShowAQueuedCreateAfterTheStoredRows() {
        val rows = listOf(Row("1", "stored"))

        val visible = overlay.overlay(rows, listOf(write(PendingWriteKind.SAVE, "local-1", "created offline")))

        assertEquals(listOf(Row("1", "stored"), Row("local-1", "created offline")), visible)
    }

    @Test
    fun shouldShowAQueuedUpdateOverTheStoredRowInItsPlace() {
        val rows = listOf(Row("1", "old"), Row("2", "other"))

        val visible = overlay.overlay(rows, listOf(write(PendingWriteKind.UPDATE, "1", "reordered")))

        assertEquals(listOf(Row("1", "reordered"), Row("2", "other")), visible)
    }

    @Test
    fun shouldHideARowWhoseDeleteIsStillQueued() {
        val rows = listOf(Row("1", "a"), Row("2", "b"))

        val visible = overlay.overlay(rows, listOf(write(PendingWriteKind.DELETE, "1")))

        assertEquals(listOf(Row("2", "b")), visible, "a pull must not bring back a row the user deleted")
    }

    @Test
    fun shouldNotShowACreateTheServerAlreadyAnswered() {
        val rows = listOf(Row("server-1", "created offline"))

        val visible =
            overlay.overlay(
                rows,
                listOf(write(PendingWriteKind.SAVE, "local-1", "created offline")),
                resolved = setOf("local-1"),
            )

        assertEquals(rows, visible, "the server's row replaces the local one instead of joining it")
    }

    @Test
    fun shouldLeaveAChangeWithoutARowFormInvisible() {
        val visible = overlay.overlay(emptyList(), listOf(write(PendingWriteKind.SAVE, "local-1", "unreadable")))

        assertEquals(emptyList(), visible)
    }

    @Test
    fun shouldIgnoreLinksBecauseTheyAreNotRows() {
        val rows = listOf(Row("1", "a"))

        val visible = overlay.overlay(rows, listOf(linkWrite("Row", PendingWriteKind.LINK, "tags", "1", "2")))

        assertEquals(rows, visible)
    }

    @Test
    fun shouldApplyChangesInTheOrderTheyWereMade() {
        val pending =
            listOf(
                write(PendingWriteKind.UPDATE, "1", "first"),
                write(PendingWriteKind.SAVE, "local-1", "new"),
                write(PendingWriteKind.DELETE, "2"),
            )

        val visible = overlay.overlay(listOf(Row("1", "a"), Row("2", "b")), pending)

        assertEquals(listOf(Row("1", "first"), Row("local-1", "new")), visible)
    }

    @Test
    fun shouldOverlayOneRowByItsIdentity() {
        val pending = listOf(write(PendingWriteKind.UPDATE, "1", "edited"), write(PendingWriteKind.DELETE, "2"))

        assertEquals(Row("1", "edited"), overlay.overlayOne("1", Row("1", "old"), pending))
        assertNull(overlay.overlayOne("2", Row("2", "b"), pending))
        assertEquals(
            Row("local-1", "new"),
            overlay.overlayOne("local-1", null, listOf(write(PendingWriteKind.SAVE, "local-1", "new"))),
        )
    }
}
