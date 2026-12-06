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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

/** Behaviour of the store every target falls back to. */
class InMemoryEntityStoreTest {

    private data class Row(val id: String, val name: String)

    private fun store() = InMemoryEntityStore<Row> { it.id }

    @Test
    fun shouldReplaceTheRowWhenPuttingTheSameIdentityTwice() = runTest {
        val store = store()

        store.put(Row("1", "first"))
        store.put(Row("1", "second"))

        assertEquals(listOf(Row("1", "second")), store.findAll())
    }

    @Test
    fun shouldKeepInsertionOrderWhenReplacingAnExistingRow() = runTest {
        val store = store()
        store.putAll(listOf(Row("1", "a"), Row("2", "b"), Row("3", "c")))

        store.put(Row("1", "changed"))

        assertEquals(
            listOf("1", "2", "3"),
            store.findAll().map { it.id },
            "a screen must not reshuffle because an unrelated row changed",
        )
    }

    @Test
    fun shouldEmitTheNewRowsWhenAWriteHappensAfterObservingStarted() = runTest {
        val store = store()

        store.put(Row("1", "a"))

        assertEquals(listOf(Row("1", "a")), store.observeAll().first())
    }

    @Test fun shouldObserveNullWhenTheRowIsAbsent() = runTest { assertNull(store().observeById("missing").first()) }

    @Test
    fun shouldRemoveOnlyTheNamedRowWhenRemovingById() = runTest {
        val store = store()
        store.putAll(listOf(Row("1", "a"), Row("2", "b")))

        store.removeById("1")

        assertEquals(listOf(Row("2", "b")), store.findAll())
    }

    @Test
    fun shouldHoldExactlyTheGivenRowsWhenReplacing() = runTest {
        val store = store()
        store.putAll(listOf(Row("1", "a"), Row("2", "b")))

        store.replaceAll(listOf(Row("2", "b"), Row("3", "c")))

        assertEquals(
            listOf(Row("2", "b"), Row("3", "c")),
            store.findAll(),
            "replacing must drop rows the new set does not name, unlike putAll",
        )
    }

    @Test
    fun shouldHoldNothingWhenCleared() = runTest {
        val store = store()
        store.putAll(listOf(Row("1", "a"), Row("2", "b")))

        store.clear()

        assertEquals(emptyList(), store.findAll())
    }

    @Test
    fun shouldKeepOnlyTheNamedRowsWhenRemovingAllExcept() = runTest {
        val store = store()
        store.putAll(listOf(Row("1", "a"), Row("2", "b"), Row("3", "c")))

        store.removeAllExcept(setOf("3", "1", "unknown"))

        assertEquals(listOf("1", "3"), store.findAll().map { it.id })
    }

    @Test
    fun shouldEmptyTheStoreWhenRemovingAllExceptNothing() = runTest {
        val store = store()
        store.putAll(listOf(Row("1", "a")))

        store.removeAllExcept(emptySet())

        assertEquals(emptyList(), store.findAll())
    }
}
