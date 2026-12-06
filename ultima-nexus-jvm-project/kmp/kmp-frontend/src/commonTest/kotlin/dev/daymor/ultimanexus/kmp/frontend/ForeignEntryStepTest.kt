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

import kotlin.test.Test
import kotlin.test.assertEquals

/** Unit tests for [stepPastForeignEntry], the direction a skip over a foreign history entry continues in. */
class ForeignEntryStepTest {

    @Test
    fun backOntoAForeignEntryGoesOnBack() {
        assertEquals(-1, stepPastForeignEntry(originIndex = 5, foreignIndex = 4, entryCount = 8))
    }

    @Test
    fun forwardOntoAForeignEntryGoesOnForward() {
        assertEquals(1, stepPastForeignEntry(originIndex = 3, foreignIndex = 4, entryCount = 8))
    }

    @Test
    fun aForeignFirstEntryReturnsToTheOrigin() {
        assertEquals(1, stepPastForeignEntry(originIndex = 1, foreignIndex = 0, entryCount = 8))
    }

    @Test
    fun aForeignLastEntryReturnsToTheOrigin() {
        assertEquals(-1, stepPastForeignEntry(originIndex = 6, foreignIndex = 7, entryCount = 8))
    }

    @Test
    fun aBrowserThatNumbersNoEntriesIsTakenToHaveGoneBack() {
        assertEquals(-1, stepPastForeignEntry(originIndex = -1, foreignIndex = -1, entryCount = 0))
    }
}
