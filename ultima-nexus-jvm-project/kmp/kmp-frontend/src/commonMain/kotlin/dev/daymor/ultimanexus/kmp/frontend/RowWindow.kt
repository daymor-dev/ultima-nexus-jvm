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

/**
 * How many rows of a long list are drawn, out of everything an offline store holds.
 *
 * An offline list is read from the device, so the filter, the ordering and the search must run over *every* row to be
 * right -- a sort by name, a tag filter and a text search cannot be answered from the first page, and with no
 * connection there is no server to ask for the rest. What does not have to be whole is the screen: resolving, joining
 * and composing ten thousand rows costs time and memory nobody sees. A window decides how much of the already-computed
 * result is put on screen, so what the person sees is identical at any window size; only the cost differs.
 *
 * It grows by [step] when the last drawn row comes within [margin] of its end, and starts over ([restarted]) whenever
 * the filter, the ordering or the search changes, so a new question begins with a small, fast screen.
 *
 * ```kotlin
 * var window by remember(filter) { mutableStateOf(RowWindow()) }
 * val shown = window.of(filter.applyTo(allRows))
 * LazyColumn(state) { items(shown) { Row(it) } }
 * LaunchedEffect(state) {
 *     snapshotFlow { state.lastVisibleIndex() }.collect { window = window.scrolledTo(it, total) }
 * }
 * ```
 *
 * @property size how many rows are shown.
 * @property step how many rows each growth adds.
 * @property margin how close to the end of the window, in rows, the last visible row has to be before it grows.
 * @property initial the size a [restarted] window goes back to.
 */
public data class RowWindow(
    val size: Int = DEFAULT_INITIAL_SIZE,
    val step: Int = DEFAULT_STEP,
    val margin: Int = DEFAULT_MARGIN,
    val initial: Int = size,
) {

    init {
        require(size >= 0) { "A window cannot show a negative number of rows: $size" }
        require(step > 0) { "A window that never grows would hide rows for good: step $step" }
        require(margin >= 0) { "A margin cannot be negative: $margin" }
        require(initial >= 0) { "A window cannot restart at a negative size: $initial" }
    }

    /**
     * The rows to draw.
     *
     * @param rows the filtered and ordered rows, whole.
     * @return the first [size] of them, or all of them when there are fewer.
     */
    public fun <T> of(rows: List<T>): List<T> = if (rows.size <= size) rows else rows.subList(0, size)

    /**
     * Whether every row is already shown.
     *
     * @param total how many rows the filter leaves.
     * @return `true` when nothing is left to reveal, which is when the list may say it has ended.
     */
    public fun reaches(total: Int): Boolean = size >= total

    /**
     * The window after the person has scrolled.
     *
     * Grows by one [step] when the last drawn row is within [margin] of the window's end and rows remain. Growth is
     * repeatable, so a fast fling over several steps reveals them one after another as the list is redrawn, and it
     * never passes [total]: a window cannot show rows that do not exist, and a store that gains rows later is revealed
     * by the next scroll.
     *
     * @param lastVisibleIndex the index of the last row on screen.
     * @param total how many rows the filter leaves.
     * @return the grown window, or this one when the person is not near its end or every row is shown.
     */
    public fun scrolledTo(lastVisibleIndex: Int, total: Int): RowWindow =
        if (!reaches(total) && lastVisibleIndex >= size - margin) {
            copy(size = minOf(total.toLong(), size.toLong() + step).toInt())
        } else {
            this
        }

    /**
     * The window back at its starting size, for when the filter, the ordering or the search changed.
     *
     * @return the restarted window, or this one when it is already there.
     */
    public fun restarted(): RowWindow = if (size == initial) this else copy(size = initial)

    public companion object {

        /** Rows shown before any scrolling. */
        public const val DEFAULT_INITIAL_SIZE: Int = 100

        /** Rows added each time the person nears the end. */
        public const val DEFAULT_STEP: Int = 100

        /** How close to the end of the window, in rows, the person has to be before it grows. */
        public const val DEFAULT_MARGIN: Int = 15
    }
}
