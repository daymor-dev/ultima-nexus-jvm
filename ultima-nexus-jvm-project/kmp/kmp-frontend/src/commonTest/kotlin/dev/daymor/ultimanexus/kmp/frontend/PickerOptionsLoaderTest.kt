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

import dev.daymor.ultimanexus.kmp.client.KmpClientException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.isActive
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest

/**
 * Tests for [PickerOptionsLoader] and [PickerOptions].
 *
 * **These exist because of a shipped defect.** A generated form's relationship dropdown was always empty: nothing
 * loaded its options, and when something did, a failed load escaped into the screen's scope with no state to report it
 * in — so "the library holds no artists" and "the request failed" rendered identically.
 */
class PickerOptionsLoaderTest {

    @Test
    fun loadsTheSourcesChoicesAndSettles() = runTest {
        val loader = PickerOptionsLoader(source = { listOf(MILES) }, scope = TestScope(testScheduler))

        loader.load()
        testScheduler.advanceUntilIdle()

        assertEquals(PickerOptions.of(listOf(MILES)), loader.state.value)
    }

    @Test
    fun reportsTheLoadAsInFlightUntilTheSourceAnswers() = runTest {
        val answer = CompletableDeferred<List<PickerOption>>()
        val loader = PickerOptionsLoader(source = { answer.await() }, scope = TestScope(testScheduler))

        loader.load()
        testScheduler.advanceUntilIdle()

        assertEquals(LoadState.Loading, loader.state.value.load)
        answer.complete(listOf(MILES))
        testScheduler.advanceUntilIdle()
        assertEquals(LoadState.Idle, loader.state.value.load)
    }

    @Test
    fun reportsATransportFailureAsStateRatherThanThrowing() = runTest {
        val scope = TestScope(testScheduler)
        val loader = PickerOptionsLoader(source = { throw KmpClientException("service unavailable") }, scope = scope)

        loader.load()
        testScheduler.advanceUntilIdle()

        val load = loader.state.value.load
        assertTrue(load is LoadState.Failed, "a failed load must be told apart from an empty one")
        assertFalse(load.message().contains("service unavailable"), "the transport's own words must not reach a screen")
    }

    @Test
    fun reportsAFailureOfTheApplicationsOwnSourceWithoutCancellingTheScope() = runTest {
        val scope = TestScope(testScheduler)
        val loader = PickerOptionsLoader(source = { error("no name") }, scope = scope)

        loader.load()
        testScheduler.advanceUntilIdle()

        val load = loader.state.value.load
        assertTrue(load is LoadState.Failed)
        assertTrue(load.failure.technicalDetail.orEmpty().contains("no name"), "the developer's account is kept")
        assertTrue(scope.isActive, "the screen's scope keeps working")
    }

    @Test
    fun keepsThePreviousChoicesWhileARetryRuns() = runTest {
        var calls = 0
        val answer = CompletableDeferred<List<PickerOption>>()
        val loader =
            PickerOptionsLoader(
                source = { if (calls++ == 0) listOf(MILES) else answer.await() },
                scope = TestScope(testScheduler),
            )
        loader.load()
        testScheduler.advanceUntilIdle()

        loader.load()
        testScheduler.advanceUntilIdle()

        assertEquals(listOf(MILES), loader.state.value.options, "a retry must not blank the dropdown")
        assertEquals(LoadState.Loading, loader.state.value.load)
    }

    @Test
    fun letsANewerLoadWinOverTheOneItSuperseded() = runTest {
        val slow = CompletableDeferred<List<PickerOption>>()
        var calls = 0
        val loader =
            PickerOptionsLoader(
                source = { if (calls++ == 0) slow.await() else listOf(COLTRANE) },
                scope = TestScope(testScheduler),
            )

        loader.load()
        testScheduler.advanceUntilIdle()
        loader.load()
        testScheduler.advanceUntilIdle()
        slow.complete(listOf(MILES))
        testScheduler.advanceUntilIdle()

        assertEquals(listOf(COLTRANE), loader.state.value.options)
    }

    @Test
    fun comparesChoicesByValueSoAnIdenticalListIsNotAChange() {
        assertEquals(PickerOptions.of(listOf(MILES)), PickerOptions.of(listOf(MILES)))
        assertEquals(PickerOptions.of(listOf(MILES)).hashCode(), PickerOptions.of(listOf(MILES)).hashCode())
        assertNotEquals(PickerOptions.of(listOf(MILES)), PickerOptions.of(listOf(MILES)).loading())
    }

    @Test
    fun copiesTheCallersListSoALaterChangeIsNotSeen() {
        val source = mutableListOf(MILES)
        val choices = PickerOptions.of(source)

        source.add(COLTRANE)

        assertEquals(listOf(MILES), choices.options)
    }

    private companion object {

        val MILES = PickerOption(id = "miles", label = "Miles Davis")

        val COLTRANE = PickerOption(id = "coltrane", label = "John Coltrane")
    }
}
