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

package dev.daymor.ultimanexus.kmp.frontend.shelf

import dev.daymor.ultimanexus.kmp.client.KmpChildEditor
import dev.daymor.ultimanexus.kmp.client.KmpChildField
import dev.daymor.ultimanexus.kmp.client.KmpChildRow
import dev.daymor.ultimanexus.kmp.client.KmpClientException

/**
 * The type the checked-in generated screens of an entity with an ordered-children editor are typed against.
 *
 * It stands in for the body a real build emits beside the screens, which the generated state holder both reads and
 * submits, so the holder and the form screen compile and run exactly as they would in a consumer's build.
 *
 * @property id the identifier, as it travels on the wire.
 * @property title the shelf title.
 */
public data class ShelfEntity(val id: String? = null, val title: String? = null)

/**
 * A stand-in for the generated multiplatform client, answering the editor from a list it keeps like the server does.
 *
 * Reading hands out the stored rows; replacing stores the list it is given, giving each row without an identifier one
 * of its own, so a test can tell what the holder sent from what the server kept.
 *
 * @property failure the failure every editor call raises, when the test wants one.
 * @property replaceFailure the failure only storing the list raises, when the test wants a read that works and a store
 *   that is refused.
 */
public class ShelfClient(
    private val failure: KmpClientException? = null,
    private val replaceFailure: KmpClientException? = null,
) {

    /** The rows the server holds, in order. */
    public val books: MutableList<KmpChildRow> = mutableListOf()

    /** The lists [replaceBooksEditor] was called with, in call order. */
    public val replaced: MutableList<List<KmpChildRow>> = mutableListOf()

    /** The identifiers [readBooksEditor] was called with, in call order. */
    public val read: MutableList<String> = mutableListOf()

    /** How many rows have been given an identifier. */
    private var assigned: Int = 0

    /**
     * Answers the stored rows, or raises the configured failure.
     *
     * @param id the parent's identifier.
     * @return the editor as stored.
     */
    public suspend fun readBooksEditor(id: String): KmpChildEditor? {
        read.add(id)
        failure?.let { throw it }
        return editor()
    }

    /**
     * Stores the list, or raises the configured failure.
     *
     * @param id the parent's identifier.
     * @param rows the list to store.
     * @return the editor as stored.
     */
    public suspend fun replaceBooksEditor(id: String, rows: List<KmpChildRow>): KmpChildEditor? {
        replaced.add(rows)
        failure?.let { throw it }
        replaceFailure?.let { throw it }
        books.clear()
        rows.forEach { row -> books.add(row.copy(id = row.id ?: "new-${++assigned}")) }
        return editor()
    }

    /**
     * Answers an empty list; the editor tests never read the rows.
     *
     * @return no records.
     */
    public suspend fun findAll(): List<ShelfEntity> = emptyList()

    /**
     * Answers nothing; the editor tests never read one record.
     *
     * @param id the identifier to look up.
     * @return `null` always.
     */
    public suspend fun findById(id: String): ShelfEntity? = null

    /**
     * Echoes the submitted body back.
     *
     * @param body the submitted request.
     * @return the body as a row.
     */
    public suspend fun save(body: ShelfEntity): ShelfEntity = ShelfEntity(id = "1", title = body.title)

    /**
     * Echoes the replacement back.
     *
     * @param id the identifier being replaced.
     * @param body the replacement request.
     * @return the body as a row.
     */
    public suspend fun updateById(id: String, body: ShelfEntity): ShelfEntity = ShelfEntity(id = id, title = body.title)

    /**
     * Accepts the removal; the editor tests never delete a record.
     *
     * @param id the identifier being removed.
     */
    public suspend fun deleteById(id: String) {

        // The holder needs the method to exist; no editor test calls it.
    }

    private fun editor(): KmpChildEditor =
        KmpChildEditor(
            name = "books",
            label = "Books",
            fields = listOf(KmpChildField("title", "Title", true)),
            rows = books.toList(),
        )
}
