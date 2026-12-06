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

package dev.daymor.ultimanexus.kmp.frontend

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** The growing window over a filtered list of offline rows: boundaries, the end of the list, and independence. */
class RowWindowTest {

    private val rows = (0 until 5_000).toList()

    @Test
    fun showsOnlyTheFirstRowsBeforeAnyScrolling() {
        val window = RowWindow()

        assertEquals(RowWindow.DEFAULT_INITIAL_SIZE, window.of(rows).size)
        assertFalse(window.reaches(rows.size))
    }

    @Test
    fun doesNotGrowWhenTheLastVisibleRowIsFarFromTheEnd() {
        val window = RowWindow()

        assertSame(window, window.scrolledTo(window.size - window.margin - 1, rows.size))
    }

    @Test
    fun growsByOneStepWhenTheLastVisibleRowIsAtTheMargin() {
        val window = RowWindow()

        assertEquals(window.size + window.step, window.scrolledTo(window.size - window.margin, rows.size).size)
    }

    @Test
    fun reachesTheEndAndStopsGrowingOnceEveryRowIsShown() {
        var window = RowWindow()

        while (!window.reaches(rows.size)) {
            window = window.scrolledTo(window.size - 1, rows.size)
        }

        assertEquals(rows.size, window.size, "growth must stop at the total, not run past it")
        assertEquals(rows, window.of(rows))
        assertSame(window, window.scrolledTo(window.size - 1, rows.size))
    }

    @Test
    fun showsEverythingWhenTheListIsShorterThanTheWindow() {
        val few = rows.take(7)
        val window = RowWindow()

        assertEquals(few, window.of(few))
        assertTrue(window.reaches(few.size))
        assertSame(window, window.scrolledTo(6, few.size))
    }

    @Test
    fun showsNothingAndIsAtTheEndWhenTheFilterLeavesNoRows() {
        assertEquals(emptyList(), RowWindow().of(emptyList<Int>()))
        assertTrue(RowWindow().reaches(0))
    }

    @Test
    fun givesTheSameResultAtAnyWindowSize() {
        val whole = rows.filter { it.toString().contains('9') }.reversed()

        assertEquals(whole.take(100), RowWindow(100).of(whole))
        assertEquals(whole.take(1_000), RowWindow(1_000).of(whole))
        assertEquals(RowWindow(100).of(whole), RowWindow(1_000).of(whole).take(100))
    }

    @Test
    fun aStoreThatGainsRowsIsRevealedByTheNextScroll() {
        val window = RowWindow(size = 100, initial = 100).scrolledTo(99, total = 100)

        assertSame(window, window.scrolledTo(99, 100))
        assertEquals(150, window.scrolledTo(99, 150).size)
    }

    @Test
    fun restartsAtItsInitialSize() {
        val grown = RowWindow(size = 50, step = 25, margin = 5).scrolledTo(49, rows.size)

        assertEquals(75, grown.size)
        assertEquals(50, grown.restarted().size)
        val restarted = grown.restarted()

        assertSame(restarted, restarted.restarted())
    }

    @Test
    fun anIndexBeforeTheMarginNeverGrows() {
        val window = RowWindow(size = 50, step = 25, margin = 5)

        assertSame(window, window.scrolledTo(-1, rows.size))
    }

    @Test
    fun aHugeStepDoesNotOverflow() {
        val window = RowWindow(size = Int.MAX_VALUE - 1, step = Int.MAX_VALUE, margin = 0, initial = 1)

        assertEquals(Int.MAX_VALUE, window.scrolledTo(Int.MAX_VALUE - 1, Int.MAX_VALUE).size)
    }

    @Test
    fun refusesAWindowThatCouldHideRowsForGood() {
        assertFailsWith<IllegalArgumentException> { RowWindow(step = 0) }
        assertFailsWith<IllegalArgumentException> { RowWindow(size = -1) }
        assertFailsWith<IllegalArgumentException> { RowWindow(margin = -1) }
    }
}
